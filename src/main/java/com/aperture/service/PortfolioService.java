package com.aperture.service;

import com.aperture.domain.Instrument;
import com.aperture.domain.JournalEvent;
import com.aperture.domain.LimitOrder;
import com.aperture.domain.LedgerReconciliation;
import com.aperture.domain.ReconciliationCheck;
import com.aperture.domain.PortfolioMath;
import com.aperture.domain.PortfolioMath.Position;
import com.aperture.domain.PortfolioMath.Side;
import org.springframework.boot.ApplicationArguments;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
public class PortfolioService implements ApplicationRunner {
    private final JdbcTemplate db;
    private final LimitOrderBook limitOrders;
    private final ApplicationEventPublisher events;
    private final EventJournal journal;
    public PortfolioService(JdbcTemplate db,LimitOrderBook limitOrders,ApplicationEventPublisher events,EventJournal journal) {
        this.db=db;this.limitOrders=limitOrders;this.events=events;this.journal=journal;
    }

    public record DemoReset() {}

    public record Account(long cash, long realized, long seq, long tick, boolean running, double volatility) {}
    public record Order(String id, String symbol, Side side, long qty, Long expectedPrice) {}
    public record Transaction(String id, String symbol, long qty, long price, Side side, long time, long realized, long total, String status, long seq) {}
    public record BenchmarkSample(long tick,long seq,List<com.aperture.domain.BenchmarkAnalytics.Pair> pairs) {}
    public record RiskSample(long tick, long equity, List<Double> returns) {}
    public record ExecutionSample(long tick,long seq,long equity,List<Transaction> executions) {}
    public record AccountingSample(Account account, Map<String,Position> positions, Map<String,Long> quotes, List<Transaction> executions) {}
    public record LedgerPage(List<Transaction> items, Long nextBeforeSeq) {}
    public record Snapshot(long time, long value) {}
    public record State(long cash, long realized, long seq, long tick, boolean running, double volatility,
                        Map<String,Position> positions, Map<String,Long> quotes, Map<String,Long> previous,
                        List<Transaction> transactions, List<Snapshot> history, List<Double> returns) {}
    public record Audit(boolean reconciled,long ledgerCash,long storedCash,long ledgerRealized,long storedRealized,long fillCount,List<String> discrepancies) {}
    public record Risk(long equity, long exposure, long unrealized, long realized, double cashWeight,
                       double largestPositionWeight, double tickVolatility, double maxDrawdown,
                       double historicalVar95, long observations, Map<String,Long> sectorExposure) {}
    public static class OrderConflict extends RuntimeException { public OrderConflict(String msg) { super(msg); } }

    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM account WHERE id=1", Integer.class)) == 0) seed();
    }
    private void seed() {
        if (Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM account WHERE id=1", Integer.class)) == 0)
            db.update("INSERT INTO account(id,cash,realized,seq,tick,running,volatility) VALUES (1,?,0,0,0,TRUE,1.0)", PortfolioMath.STARTING_CASH);
        else db.update("UPDATE account SET cash=?,realized=0,seq=0,tick=0,running=TRUE,volatility=1.0 WHERE id=1",PortfolioMath.STARTING_CASH);
        for (Instrument a:Instrument.UNIVERSE)
            db.update("INSERT INTO quote(symbol,price,reference_price) VALUES (?,?,?)",a.symbol(),a.initialPrice(),Math.round(a.initialPrice()*.99));
        long[][] seeds={{60,17800},{40,39900},{110,11900},{40,21800},{25,54800},{25,23500}};
        long cash=PortfolioMath.STARTING_CASH, time=System.currentTimeMillis()-7*86400000L;
        for (int i=0;i<seeds.length;i++) {
            String symbol=Instrument.UNIVERSE.get(i).symbol();long qty=seeds[i][0],price=seeds[i][1],total=qty*price;
            db.update("INSERT INTO portfolio_position(account_id,symbol,qty,cost) VALUES (1,?,?,?)",symbol,qty,total);
            db.update("INSERT INTO trade_fill(account_id,request_id,seq,symbol,side,qty,price,total,realized,executed_at) VALUES (1,?,?,?,?,?,?,?,?,?)","seed-"+symbol,i+1,symbol,"buy",qty,price,total,0,time);
            cash-=total;
        }
        db.update("UPDATE account SET cash=?,seq=? WHERE id=1",cash,seeds.length);
        db.update("INSERT INTO equity_snapshot(account_id,tick,observed_at,equity,tick_return) VALUES (1,0,?,?,0.0)",System.currentTimeMillis(), equity(cash));
    }
    private Account account() {
        // Every reader/writer uses one database mutex. A snapshot cannot observe half an execution.
        return db.queryForObject("SELECT cash,realized,seq,tick,running,volatility FROM account WHERE id=1 FOR UPDATE",
            (rs,i)->new Account(rs.getLong(1),rs.getLong(2),rs.getLong(3),rs.getLong(4),rs.getBoolean(5),rs.getDouble(6)));
    }
    private Map<String,Long> quotes(String column) {
        // Column is called only with constants from this class.
        Map<String,Long> result = new LinkedHashMap<>();
        db.query("SELECT symbol,"+column+" FROM quote ORDER BY symbol",rs->{result.put(rs.getString(1),rs.getLong(2));});
        return result;
    }
    private Map<String,Position> positions() {
        Map<String,Position> result = new LinkedHashMap<>();
        db.query("SELECT symbol,qty,cost FROM portfolio_position WHERE account_id=1 ORDER BY symbol",rs->{result.put(rs.getString(1),new Position(rs.getLong(2),rs.getLong(3)));});
        return result;
    }
    private Transaction mapTrade(java.sql.ResultSet rs,int i) throws java.sql.SQLException {
        return new Transaction(rs.getString("request_id"),rs.getString("symbol"),rs.getLong("qty"),rs.getLong("price"),
                Side.valueOf(rs.getString("side")),rs.getLong("executed_at"),rs.getLong("realized"),rs.getLong("total"),"FILLED",rs.getLong("seq"));
    }
    private long equity(long cash) {
        Long invested=db.queryForObject("SELECT COALESCE(SUM(p.qty*q.price),0) FROM portfolio_position p JOIN quote q ON q.symbol=p.symbol WHERE p.account_id=1",Long.class);
        return Math.addExact(cash,Objects.requireNonNull(invested));
    }
    @Transactional
    public State snapshot() { return snapshot(true); }
    @Transactional
    public State snapshot(boolean includeTransactions) {
        Account a=account();
        List<Snapshot> history=db.query("SELECT observed_at,equity FROM equity_snapshot WHERE account_id=1 ORDER BY tick",(rs,i)->new Snapshot(rs.getLong(1),rs.getLong(2)));
        List<Double> returns=db.query("SELECT tick_return FROM equity_snapshot WHERE account_id=1 AND tick>0 ORDER BY tick",(rs,i)->rs.getDouble(1));
        return new State(a.cash,a.realized,a.seq,a.tick,a.running,a.volatility,positions(),quotes("price"),quotes("reference_price"),
                includeTransactions?db.query("SELECT * FROM trade_fill WHERE account_id=1 ORDER BY seq DESC",this::mapTrade):List.of(),history,returns);
    }
    /** Capture the allocation input under the same account mutex as trading. */
    @Transactional
    public com.aperture.domain.RebalancePlanner.Plan rebalance(com.aperture.domain.AllocationTargets targets) {
        Account a=account();
        return com.aperture.domain.RebalancePlanner.plan(a.tick(),a.seq(),a.cash(),positions(),quotes("price"),targets);
    }
    /** Match benchmark and account returns by the same persisted simulation tick. */
    @Transactional
    public BenchmarkSample benchmarkSample(){
        Account a=account();
        var pairs=db.query("SELECT e.tick,e.tick_return,b.benchmark_return FROM equity_snapshot e JOIN benchmark_tick b ON e.tick=b.tick AND e.account_id=b.account_id WHERE e.account_id=1 ORDER BY e.tick",
            (rs,i)->new com.aperture.domain.BenchmarkAnalytics.Pair(rs.getLong(1),rs.getDouble(2),rs.getDouble(3)));
        return new BenchmarkSample(a.tick(),a.seq(),List.copyOf(pairs));
    }
    /** Capture a consistent, bounded input sample; release the database lock before simulation. */
    @Transactional
    public RiskSample riskSample() {
        Account a=account();
        List<Double> returns=db.query("SELECT tick_return FROM equity_snapshot WHERE account_id=1 AND tick>0 ORDER BY tick",(rs,i)->rs.getDouble(1));
        return new RiskSample(a.tick(),equity(a.cash()),List.copyOf(returns));
    }
    /** Capture one consistent, bounded ledger and current marks before replay. */
    @Transactional
    public AccountingSample accountingSample() {
        Account a=account();
        int max=com.aperture.domain.LotAccounting.MAX_FILLS;
        if(a.seq()>max)throw new IllegalArgumentException("Accounting comparison supports up to 25000 fills");
        List<Transaction> executions=db.query("SELECT * FROM trade_fill WHERE account_id=1 ORDER BY seq LIMIT ?",this::mapTrade,max+1);
        return new AccountingSample(a,Map.copyOf(positions()),Map.copyOf(quotes("price")),List.copyOf(executions));
    }
    /** Filter at the database and capture marks/ledger under a single account lock. */
    @Transactional
    public ExecutionSample executionSample(com.aperture.domain.ExecutionFilter filter) {
        Account a=account();
        var sql=new StringBuilder("SELECT * FROM trade_fill WHERE account_id=1");
        List<Object> args=new ArrayList<>();
        if(filter.fromSeq()!=null){sql.append(" AND seq>=?");args.add(filter.fromSeq());}
        if(filter.toSeq()!=null){sql.append(" AND seq<=?");args.add(filter.toSeq());}
        if(filter.symbol()!=null){sql.append(" AND symbol=?");args.add(filter.symbol());}
        if(filter.side()!=null){sql.append(" AND side=?");args.add(filter.side().name());}
        sql.append(" ORDER BY seq LIMIT ?");args.add(com.aperture.domain.ExecutionFilter.MAX_MATCHES+1);
        var rows=db.query(sql.toString(),this::mapTrade,args.toArray());
        if(rows.size()>com.aperture.domain.ExecutionFilter.MAX_MATCHES)
            throw new IllegalArgumentException("Execution report supports up to 25000 matching fills; narrow the filters");
        return new ExecutionSample(a.tick(),a.seq(),equity(a.cash()),List.copyOf(rows));
    }
    /** Descending keyset pagination avoids unbounded reads and OFFSET under new fills. */
    @Transactional(readOnly=true)
    public LedgerPage ledger(Long beforeSeq, int limit, String symbol, Side side) {
        if(limit<1 || limit>200 || (beforeSeq!=null && beforeSeq<1))
            throw new IllegalArgumentException("Limit must be 1–200 and cursor positive");
        if(symbol!=null && Instrument.UNIVERSE.stream().noneMatch(i->i.symbol().equals(symbol)))
            throw new IllegalArgumentException("Unknown instrument");
        var sql=new StringBuilder("SELECT * FROM trade_fill WHERE account_id=1");
        List<Object> args=new ArrayList<>();
        if(beforeSeq!=null){sql.append(" AND seq<?");args.add(beforeSeq);}
        if(symbol!=null){sql.append(" AND symbol=?");args.add(symbol);}
        if(side!=null){sql.append(" AND side=?");args.add(side.name());}
        sql.append(" ORDER BY seq DESC LIMIT ?");args.add(limit+1);
        var rows=db.query(sql.toString(),this::mapTrade,args.toArray());
        boolean more=rows.size()>limit;
        var items=List.copyOf(rows.subList(0,Math.min(limit,rows.size())));
        return new LedgerPage(items,more?items.getLast().seq():null);
    }
    @Transactional
    public com.aperture.domain.LimitOrderAudit.Result auditLimits(){
        account();
        return auditLimitsLocked();
    }
    private com.aperture.domain.LimitOrderAudit.Result auditLimitsLocked(){
        var orders=limitOrders.all();
        var fills=db.query("SELECT f.* FROM trade_fill f JOIN limit_order l ON f.request_id=l.request_id AND f.account_id=l.account_id WHERE f.account_id=1 ORDER BY f.seq",this::mapTrade)
            .stream().map(t->new com.aperture.domain.LimitOrderAudit.Fill(t.id(),t.seq(),t.symbol(),t.side(),t.qty(),t.price())).toList();
        return com.aperture.domain.LimitOrderAudit.reconcile(orders,fills);
    }
    @Transactional
    public LimitOrder.View placeLimit(LimitOrder.Request request){
        Account a=account();
        var prior=limitOrders.find(request.id());
        if(prior.isPresent()){
            if(!prior.get().matches(request))throw new OrderConflict("Order ID already used for a different limit order");
            return prior.get();
        }
        if(!db.query("SELECT * FROM trade_fill WHERE account_id=1 AND request_id=?",this::mapTrade,request.id()).isEmpty())
            throw new OrderConflict("Order ID already used for an execution");
        if(limitOrders.openCount()>=LimitOrder.MAX_OPEN||limitOrders.count()>=LimitOrder.MAX_RETAINED)
            throw new IllegalArgumentException("Limit order capacity reached");
        var submitted=limitOrders.insert(request,a.tick());
        journal.append(JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_SUBMITTED,submitted));
        return submitted;
    }
    @Transactional
    public LimitOrder.Page limitPage(Long before,int limit,LimitOrder.Status status){
        account();return limitOrders.page(before,limit,status);
    }
    @Transactional
    public LimitOrder.View limitOrder(String id){
        account();return limitOrders.find(id).orElseThrow(()->new IllegalArgumentException("Unknown limit order"));
    }
    @Transactional
    public LimitOrder.View cancelLimit(String id){
        account();
        var order=limitOrders.find(id).orElseThrow(()->new IllegalArgumentException("Unknown limit order"));
        if(order.status()==LimitOrder.Status.CANCELLED)return order;
        if(order.status()!=LimitOrder.Status.OPEN)throw new OrderConflict("Only open limit orders can be cancelled");
        var cancelled=limitOrders.finish(id,LimitOrder.Status.CANCELLED,null,"Cancelled by user");
        journal.append(JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_CANCELLED,cancelled));
        return cancelled;
    }
    /** Look up a current-ledger execution under the same account lock used for writes. */
    @Transactional
    public Optional<Transaction> executionByRequestId(String requestId){
        if(requestId==null||!requestId.matches("[A-Za-z0-9_-]{1,80}"))
            throw new IllegalArgumentException("Invalid execution request ID");
        account();
        return db.query("SELECT * FROM trade_fill WHERE account_id=1 AND request_id=?",
            this::mapTrade,requestId).stream().findFirst();
    }
    @Transactional
    public Transaction execute(Order order) {
        if(order.id==null || !order.id.matches("[A-Za-z0-9_-]{1,80}") || order.symbol==null || order.side==null)
            throw new IllegalArgumentException("Invalid order request");
        Account a=account();
        if(limitOrders.find(order.id).isPresent())throw new OrderConflict("Order ID belongs to a limit order");
        var existing=db.query("SELECT * FROM trade_fill WHERE account_id=1 AND request_id=?",this::mapTrade,order.id);
        if(!existing.isEmpty()){
            Transaction t=existing.getFirst();
            if(!t.symbol.equals(order.symbol)||t.qty!=order.qty||t.side!=order.side)
                throw new OrderConflict("Order ID is already used by a different order");
            return t;
        }
        return executeLocked(order,a);
    }
    private Transaction executeLocked(Order order,Account a){
        Long price=quotes("price").get(order.symbol);
        if(price==null) throw new IllegalArgumentException("Unknown instrument");
        if(order.expectedPrice!=null && order.expectedPrice.longValue()!=price)
            throw new OrderConflict("Quote changed; refresh the ticket and retry");
        Position old=positions().getOrDefault(order.symbol,new Position(0,0));
        PortfolioMath.Fill fill=PortfolioMath.execute(a.cash,old,order.side,order.qty,price);
        long seq=Math.addExact(a.seq,1), time=System.currentTimeMillis();
        long realized=Math.addExact(a.realized,fill.realized());
        if(fill.position().qty()==0) db.update("DELETE FROM portfolio_position WHERE account_id=1 AND symbol=?",order.symbol);
        else if(old.qty()==0) db.update("INSERT INTO portfolio_position(account_id,symbol,qty,cost) VALUES (1,?,?,?)",order.symbol,fill.position().qty(),fill.position().cost());
        else db.update("UPDATE portfolio_position SET qty=?,cost=? WHERE account_id=1 AND symbol=?",fill.position().qty(),fill.position().cost(),order.symbol);
        db.update("UPDATE account SET cash=?,realized=?,seq=? WHERE id=1",fill.cash(),realized,seq);
        db.update("INSERT INTO trade_fill(account_id,request_id,seq,symbol,side,qty,price,total,realized,executed_at) VALUES (1,?,?,?,?,?,?,?,?,?)",order.id,seq,order.symbol,order.side.name(),order.qty,price,fill.total(),fill.realized(),time);
        journal.append(JournalEvent.Draft.fill(order.id,order.symbol,order.side,order.qty,price,seq,time));
        return new Transaction(order.id,order.symbol,order.qty,price,order.side,time,fill.realized(),fill.total(),"FILLED",seq);
    }
    @Transactional
    public void tick() {
        Account a=account();
        if(!a.running)return;
        long prior=equity(a.cash);
        Map<String,Long> prices=quotes("price");
        long benchmarkBefore=prices.get(com.aperture.domain.BenchmarkAnalytics.SYMBOL),benchmarkAfter=benchmarkBefore;
        var rng=ThreadLocalRandom.current();
        double common=(rng.nextDouble()-.5)*.006*a.volatility;
        for(Instrument i:Instrument.UNIVERSE){
            double move=common+(rng.nextDouble()-.5)*i.volatility()*.5*a.volatility;
            long price=Math.max(1,Math.round(prices.get(i.symbol())*(1+move)));
            db.update("UPDATE quote SET price=? WHERE symbol=?",price,i.symbol());
            if(i.symbol().equals(com.aperture.domain.BenchmarkAnalytics.SYMBOL))benchmarkAfter=price;
        }
        long current=equity(a.cash),tick=a.tick+1;
        db.update("UPDATE account SET tick=? WHERE id=1",tick);
        db.update("INSERT INTO equity_snapshot(account_id,tick,observed_at,equity,tick_return) VALUES (1,?,?,?,?)",tick,System.currentTimeMillis(),current,(current-prior)/(double)prior);
        db.update("INSERT INTO benchmark_tick (account_id,tick,benchmark_return) VALUES (1,?,?)",tick,(benchmarkAfter-benchmarkBefore)/(double)benchmarkBefore);
        db.update("DELETE FROM benchmark_tick WHERE account_id=1 AND tick<?",Math.max(0,tick-299));
        db.update("DELETE FROM equity_snapshot WHERE account_id=1 AND tick<?",Math.max(0,tick-299));
        matchLimits();
    }
    /** FIFO submission order, evaluated at each active simulated tick. No funds are reserved. */
    private void matchLimits(){
        var marks=quotes("price");
        for(var order:limitOrders.open()){
            long mark=marks.get(order.symbol());
            if(!LimitOrder.marketable(order.side(),mark,order.limitPrice()))continue;
            Transaction fill;
            try{
                fill=executeLocked(new Order(order.id(),order.symbol(),order.side(),order.quantity(),mark),account());
            }catch(IllegalArgumentException|ArithmeticException invalid){
                var rejected=limitOrders.finish(order.id(),LimitOrder.Status.REJECTED,null,"Insufficient funds/inventory or accounting limit");
                journal.append(JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_REJECTED,rejected));
                continue;
            }
            var matched=limitOrders.finish(order.id(),LimitOrder.Status.FILLED,fill.seq(),null);
            journal.append(JournalEvent.Draft.limit(JournalEvent.Type.LIMIT_FILLED,matched));
        }
    }
    @Transactional
    public void setFeed(Boolean running,Double volatility){
        Account a=account();
        double v=volatility==null?a.volatility:volatility;
        if(v!=.5&&v!=1&&v!=3) throw new IllegalArgumentException("Volatility must be 0.5, 1 or 3");
        db.update("UPDATE account SET running=?,volatility=? WHERE id=1",running==null?a.running:running,v);
    }
    @Transactional
    public void reset(){
        account();
        limitOrders.clear();
        db.update("DELETE FROM benchmark_tick WHERE account_id=1");db.update("DELETE FROM equity_snapshot WHERE account_id=1");db.update("DELETE FROM trade_fill WHERE account_id=1");db.update("DELETE FROM portfolio_position WHERE account_id=1");
        db.update("DELETE FROM quote");seed();
        journal.append(JournalEvent.Draft.reset(account().seq(),System.currentTimeMillis()));
        events.publishEvent(new DemoReset());
    }
    /** One account lock for both audits. Never label a truncated ledger as reconciled. */
    @Transactional
    public ReconciliationCheck reconciliationCheck(){
        Account a=account();
        if(a.seq()>ReconciliationCheck.MAX_FILLS||limitOrders.count()>LimitOrder.MAX_RETAINED)
            return ReconciliationCheck.capacity(a.tick(),a.seq());
        var ledger=db.query("SELECT * FROM trade_fill WHERE account_id=1 ORDER BY seq LIMIT ?",this::mapTrade,ReconciliationCheck.MAX_FILLS+1);
        if(ledger.size()>ReconciliationCheck.MAX_FILLS)
            return ReconciliationCheck.capacity(a.tick(),a.seq());
        var accountAudit=reconcileLocked(a,ledger);
        var orderAudit=auditLimitsLocked();
        return ReconciliationCheck.examined(a.tick(),a.seq(),ledger.size(),orderAudit.orders(),
            accountAudit.reconciled(),orderAudit.reconciled());
    }
    @Transactional
    public Audit reconcile(){
        Account a=account();
        var ledger=db.query("SELECT * FROM trade_fill WHERE account_id=1 ORDER BY seq",this::mapTrade);
        return reconcileLocked(a,ledger);
    }
    private Audit reconcileLocked(Account a,List<Transaction> ledger){
        var executions=ledger.stream().map(t->new LedgerReconciliation.Execution(
            t.id(),t.seq(),t.symbol(),t.side(),t.qty(),t.price(),t.total(),t.realized())).toList();
        var result=LedgerReconciliation.replay(executions,a.cash(),a.realized(),a.seq(),positions());
        return new Audit(result.reconciled(),result.cash(),a.cash(),result.realized(),a.realized(),ledger.size(),result.discrepancies());
    }

    @Transactional
    public com.aperture.domain.StressScenario.Result stress(int defaultBps, Map<String,Integer> sectorShocks){
        var r=risk();
        return com.aperture.domain.StressScenario.calculate(Math.subtractExact(r.equity(),r.exposure()),
            r.sectorExposure(),defaultBps,sectorShocks);
    }
    @Transactional
    public Risk risk(){
        State s=snapshot(false);
        long exposure=0,cost=0,max=0;
        Map<String,Long> sectors=new TreeMap<>();
        var instruments=Instrument.UNIVERSE.stream().collect(Collectors.toMap(Instrument::symbol,i->i));
        for(var e:s.positions.entrySet()){
            long v=Math.multiplyExact(e.getValue().qty(),s.quotes.get(e.getKey()));
            exposure=Math.addExact(exposure,v);cost=Math.addExact(cost,e.getValue().cost());max=Math.max(max,v);
            sectors.merge(instruments.get(e.getKey()).sector(),v,Math::addExact);
        }
        long equity=Math.addExact(s.cash,exposure);
        return new Risk(equity,exposure,exposure-cost,s.realized,s.cash/(double)equity,max/(double)equity,
            PortfolioMath.sampleVolatility(s.returns),PortfolioMath.maxDrawdown(s.history.stream().map(Snapshot::value).toList()),
            PortfolioMath.historicalVar(s.returns,.95),s.returns.size(),sectors);
    }
}
