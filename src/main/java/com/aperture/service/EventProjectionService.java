package com.aperture.service;

import com.aperture.domain.EventProjection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

@Service
public class EventProjectionService {
    private final JdbcTemplate db;
    private final EventJournal journal;
    public EventProjectionService(JdbcTemplate db,EventJournal journal){this.db=db;this.journal=journal;}

    private EventProjection map(ResultSet r,int row)throws SQLException{
        return new EventProjection(r.getLong("cursor_id"),r.getLong("processed"),r.getLong("buy_fills"),
            r.getLong("sell_fills"),r.getLong("buy_notional"),r.getLong("sell_notional"),r.getLong("submitted"),
            r.getLong("cancelled"),r.getLong("matched"),r.getLong("rejected"),r.getLong("resets"),r.getLong("last_reset"));
    }
    private EventProjection locked(){
        return Objects.requireNonNull(db.queryForObject("SELECT * FROM event_projection WHERE id=1 AND account_id=1 FOR UPDATE",this::map));
    }
    private void persist(EventProjection p){
        if(db.update("""
            UPDATE event_projection SET cursor_id=?,processed=?,buy_fills=?,sell_fills=?,buy_notional=?,
                sell_notional=?,submitted=?,cancelled=?,matched=?,rejected=?,resets=?,last_reset=? WHERE id=1 AND account_id=1
            """,p.cursor(),p.processed(),p.buyFills(),p.sellFills(),p.buyNotionalCents(),p.sellNotionalCents(),
                p.submitted(),p.cancelled(),p.matched(),p.rejected(),p.resets(),p.lastResetId())!=1)
            throw new IllegalStateException("Projection checkpoint missing");
    }
    public record Status(EventProjection totals,long pendingCount,long latestEventId,Long oldestPendingEventId,Long oldestPendingOccurredAt){}
    @Transactional
    public Status status(){return statusLocked(locked());}
    private Status statusLocked(EventProjection totals){
        // Both aggregate and head are evaluated in one statement, including concurrent inserts.
        return db.queryForObject("""
            SELECT c.pending,c.latest,h.event_id,h.occurred_at
            FROM (SELECT COUNT(*) AS pending,COALESCE(MAX(event_id),?) AS latest
                FROM financial_event WHERE account_id=1 AND event_id>?) c
            LEFT JOIN (SELECT event_id,occurred_at FROM financial_event
                WHERE account_id=1 AND event_id>? ORDER BY event_id LIMIT 1) h ON 1=1
            """,(r,i)->new Status(totals,r.getLong("pending"),r.getLong("latest"),
                r.getObject("event_id",Long.class),r.getObject("occurred_at",Long.class)),
            totals.cursor(),totals.cursor(),totals.cursor());
    }
    public record Audit(boolean reconciled,EventProjection stored,EventProjection expected){}
    /** Independent SQL aggregation over the processed prefix; never repair silently. */
    @Transactional
    public Audit audit(){return auditLocked(locked());}
    private Audit auditLocked(EventProjection p){
        var expected=db.queryForObject("""
            SELECT COALESCE(MAX(event_id),0) AS cursor_id, COUNT(*) AS processed,
              COALESCE(SUM(CASE WHEN event_type='FILL_EXECUTED' AND side='buy' THEN 1 ELSE 0 END),0) AS buy_fills,
              COALESCE(SUM(CASE WHEN event_type='FILL_EXECUTED' AND side='sell' THEN 1 ELSE 0 END),0) AS sell_fills,
              COALESCE(SUM(CASE WHEN event_type='FILL_EXECUTED' AND side='buy' THEN quantity*price_cents ELSE 0 END),0) AS buy_notional,
              COALESCE(SUM(CASE WHEN event_type='FILL_EXECUTED' AND side='sell' THEN quantity*price_cents ELSE 0 END),0) AS sell_notional,
              COALESCE(SUM(CASE WHEN event_type='LIMIT_SUBMITTED' THEN 1 ELSE 0 END),0) AS submitted,
              COALESCE(SUM(CASE WHEN event_type='LIMIT_CANCELLED' THEN 1 ELSE 0 END),0) AS cancelled,
              COALESCE(SUM(CASE WHEN event_type='LIMIT_FILLED' THEN 1 ELSE 0 END),0) AS matched,
              COALESCE(SUM(CASE WHEN event_type='LIMIT_REJECTED' THEN 1 ELSE 0 END),0) AS rejected,
              COALESCE(SUM(CASE WHEN event_type='DEMO_RESET' THEN 1 ELSE 0 END),0) AS resets,
              COALESCE(MAX(CASE WHEN event_type='DEMO_RESET' THEN event_id ELSE 0 END),0) AS last_reset
              FROM financial_event WHERE account_id=1 AND event_id<=?
            """,this::map,p.cursor());
        return new Audit(p.equals(expected),p,expected);
    }
    public record Inspection(Status status,Audit audit){}
    /** The audit and status refer to exactly the same locked checkpoint, even with competing workers. */
    @Transactional
    public Inspection inspect(){
        var p=locked();
        return new Inspection(statusLocked(p),auditLocked(p));
    }
    public record Batch(int processedInBatch,EventProjection totals,boolean hasMore){}
    /** Serialized workers fold a bounded committed page and save totals + cursor atomically. */
    @Transactional
    public Batch advance(int limit){
        EventJournal.validateLimit(limit);
        var before=locked();
        var page=journal.replay(before.cursor(),limit,null);
        var next=before;
        for(var event:page.items())next=next.apply(event);
        if(!page.items().isEmpty())persist(next);
        return new Batch(page.items().size(),next,page.hasMore());
    }
}
