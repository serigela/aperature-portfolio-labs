package com.aperture.service;

import com.aperture.domain.LimitOrder;
import com.aperture.domain.PortfolioMath.Side;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.sql.*;
import java.util.*;

/** Repository operations run under the caller's account-row transaction lock. */
@Repository
public class LimitOrderBook {
    private final JdbcTemplate db;
    public LimitOrderBook(JdbcTemplate db){this.db=db;}
    private LimitOrder.View map(ResultSet r,int row)throws SQLException{
        return new LimitOrder.View(r.getString("request_id"),r.getLong("order_seq"),r.getString("symbol"),
            Side.valueOf(r.getString("side")),r.getLong("quantity"),r.getLong("limit_price"),
            LimitOrder.Status.valueOf(r.getString("status")),r.getLong("created_tick"),r.getLong("created_at"),
            r.getLong("updated_at"),r.getObject("fill_seq",Long.class),r.getString("reason"));
    }
    public Optional<LimitOrder.View> find(String id){
        return db.query("SELECT * FROM limit_order WHERE account_id=1 AND request_id=?",this::map,id).stream().findFirst();
    }
    public long count(){return Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM limit_order WHERE account_id=1",Long.class));}
    public long openCount(){return Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM limit_order WHERE account_id=1 AND status='OPEN'",Long.class));}
    @Transactional(propagation=Propagation.MANDATORY)
    public LimitOrder.View insert(LimitOrder.Request r,long tick){
        long seq=Math.addExact(Objects.requireNonNull(db.queryForObject("SELECT COALESCE(MAX(order_seq),0) FROM limit_order WHERE account_id=1",Long.class)),1);
        long now=System.currentTimeMillis();
        db.update("INSERT INTO limit_order (account_id,request_id,order_seq,symbol,side,quantity,limit_price,status,created_tick,created_at,updated_at) VALUES (1,?,?,?,?,?,?,'OPEN',?,?,?)",
            r.id(),seq,r.symbol(),r.side().name(),r.quantity(),r.limitPrice(),tick,now,now);
        return find(r.id()).orElseThrow();
    }
    public List<LimitOrder.View> open(){
        return db.query("SELECT * FROM limit_order WHERE account_id=1 AND status='OPEN' ORDER BY order_seq LIMIT ?",this::map,LimitOrder.MAX_OPEN);
    }
    public LimitOrder.Page page(Long before,int limit,LimitOrder.Status status){
        if(limit<1||limit>200||(before!=null&&before<1))throw new IllegalArgumentException("Invalid limit order page");
        var sql=new StringBuilder("SELECT * FROM limit_order WHERE account_id=1");var args=new ArrayList<Object>();
        if(before!=null){sql.append(" AND order_seq<?");args.add(before);}
        if(status!=null){sql.append(" AND status=?");args.add(status.name());}
        sql.append(" ORDER BY order_seq DESC LIMIT ?");args.add(limit+1);
        var rows=db.query(sql.toString(),this::map,args.toArray());
        var items=List.copyOf(rows.subList(0,Math.min(rows.size(),limit)));
        return new LimitOrder.Page(items,rows.size()>limit?items.getLast().orderSeq():null);
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public LimitOrder.View finish(String id,LimitOrder.Status status,Long fillSeq,String reason){
        if(status==LimitOrder.Status.OPEN)throw new IllegalArgumentException("Terminal status required");
        int changed=db.update("UPDATE limit_order SET status=?,fill_seq=?,reason=?,updated_at=? WHERE account_id=1 AND request_id=? AND status='OPEN'",
            status.name(),fillSeq,reason,System.currentTimeMillis(),id);
        if(changed!=1)throw new IllegalStateException("Conditional order was not open");
        return find(id).orElseThrow();
    }
    public List<LimitOrder.View> all(){
        var rows=db.query("SELECT * FROM limit_order WHERE account_id=1 ORDER BY order_seq LIMIT ?",this::map,LimitOrder.MAX_RETAINED+1);
        if(rows.size()>LimitOrder.MAX_RETAINED)throw new IllegalStateException("Limit order history exceeds capacity");
        return List.copyOf(rows);
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void clear(){db.update("DELETE FROM limit_order WHERE account_id=1");}
}
