package com.aperture.service;

import com.aperture.domain.JournalEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import com.aperture.domain.PortfolioMath.Side;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Journal writes participate in the caller's financial transaction. */
@Repository
public class EventJournal {
    private final JdbcTemplate db;
    public EventJournal(JdbcTemplate db){this.db=db;}

    private JournalEvent map(ResultSet r,int row)throws SQLException{
        String side=r.getString("side");
        return new JournalEvent(r.getLong("event_id"),JournalEvent.Type.valueOf(r.getString("event_type")),
            r.getString("request_id"),r.getString("symbol"),side==null?null:Side.valueOf(side),
            r.getObject("quantity",Long.class),r.getObject("price_cents",Long.class),
            r.getObject("ledger_seq",Long.class),r.getObject("order_seq",Long.class),
            r.getString("reason"),r.getLong("occurred_at"));
    }

    public record ReplayPage(List<JournalEvent> items,long nextAfterId,boolean hasMore){}
    static void validateLimit(int limit){
        if(limit<1||limit>200)throw new IllegalArgumentException("Event page limit must be 1–200");
    }
    /** Ascending committed-event replay. Advance only after the consumer processes the page. */
    @Transactional(readOnly=true)
    public ReplayPage replay(long afterId,int limit,JournalEvent.Type type){
        return replay(afterId,limit,type,null);
    }
    /** Optional inclusive high-water boundary makes a finite training replay reproducible. */
    @Transactional(readOnly=true)
    public ReplayPage replay(long afterId,int limit,JournalEvent.Type type,Long throughId){
        validateLimit(limit);
        if(afterId<0||(throughId!=null&&throughId<afterId))
            throw new IllegalArgumentException("Invalid event replay range");
        var sql=new StringBuilder("SELECT * FROM financial_event WHERE account_id=1 AND event_id>?");
        var args=new ArrayList<Object>();args.add(afterId);
        if(throughId!=null){sql.append(" AND event_id<=?");args.add(throughId);}
        if(type!=null){sql.append(" AND event_type=?");args.add(type.name());}
        sql.append(" ORDER BY event_id LIMIT ?");args.add(limit+1);
        var rows=db.query(sql.toString(),this::map,args.toArray());
        var items=List.copyOf(rows.subList(0,Math.min(rows.size(),limit)));
        return new ReplayPage(items,items.isEmpty()?afterId:items.getLast().eventId(),rows.size()>limit);
    }
    public record RecentPage(List<JournalEvent> items,Long nextBeforeId){}
    /** Newest-first inspection; independent of consumer replay checkpoints. */
    @Transactional(readOnly=true)
    public RecentPage recent(Long beforeId,int limit,JournalEvent.Type type){
        validateLimit(limit);
        if(beforeId!=null&&beforeId<1)throw new IllegalArgumentException("Event cursor must be positive");
        var sql=new StringBuilder("SELECT * FROM financial_event WHERE account_id=1");
        var args=new ArrayList<Object>();
        if(beforeId!=null){sql.append(" AND event_id<?");args.add(beforeId);}
        if(type!=null){sql.append(" AND event_type=?");args.add(type.name());}
        sql.append(" ORDER BY event_id DESC LIMIT ?");args.add(limit+1);
        var rows=db.query(sql.toString(),this::map,args.toArray());
        var items=List.copyOf(rows.subList(0,Math.min(rows.size(),limit)));
        return new RecentPage(items,rows.size()>limit?items.getLast().eventId():null);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void append(JournalEvent.Draft event){
        int rows=db.update("""
            INSERT INTO financial_event(account_id,event_type,request_id,symbol,side,quantity,price_cents,
              ledger_seq,order_seq,reason,occurred_at) VALUES (1,?,?,?,?,?,?,?,?,?,?)
            """,event.type().name(),event.requestId(),event.symbol(),event.side()==null?null:event.side().name(),
            event.quantity(),event.priceCents(),event.ledgerSeq(),event.orderSeq(),event.reason(),event.occurredAt());
        if(rows!=1)throw new IllegalStateException("Financial event was not persisted");
    }
}
