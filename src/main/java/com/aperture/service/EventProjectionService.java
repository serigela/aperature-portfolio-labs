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
        return Objects.requireNonNull(db.queryForObject("SELECT * FROM event_projection WHERE id=1 FOR UPDATE",this::map));
    }
    private void persist(EventProjection p){
        if(db.update("""
            UPDATE event_projection SET cursor_id=?,processed=?,buy_fills=?,sell_fills=?,buy_notional=?,
                sell_notional=?,submitted=?,cancelled=?,matched=?,rejected=?,resets=?,last_reset=? WHERE id=1
            """,p.cursor(),p.processed(),p.buyFills(),p.sellFills(),p.buyNotionalCents(),p.sellNotionalCents(),
                p.submitted(),p.cancelled(),p.matched(),p.rejected(),p.resets(),p.lastResetId())!=1)
            throw new IllegalStateException("Projection checkpoint missing");
    }
    public record Status(EventProjection totals,long pendingCount,long latestEventId){}
    @Transactional
    public Status status(){
        var totals=locked();
        return db.queryForObject("SELECT COUNT(*) AS pending, COALESCE(MAX(event_id),?) AS latest FROM financial_event WHERE event_id>?",
            (r,i)->new Status(totals,r.getLong("pending"),r.getLong("latest")),totals.cursor(),totals.cursor());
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
