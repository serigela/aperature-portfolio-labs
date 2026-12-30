package com.aperture.service;

import com.aperture.domain.JournalEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Journal writes participate in the caller's financial transaction. */
@Repository
public class EventJournal {
    private final JdbcTemplate db;
    public EventJournal(JdbcTemplate db){this.db=db;}

    @Transactional(propagation=Propagation.MANDATORY)
    public void append(JournalEvent.Draft event){
        int rows=db.update("""
            INSERT INTO financial_event(event_type,request_id,symbol,side,quantity,price_cents,
              ledger_seq,order_seq,reason,occurred_at) VALUES (?,?,?,?,?,?,?,?,?,?)
            """,event.type().name(),event.requestId(),event.symbol(),event.side()==null?null:event.side().name(),
            event.quantity(),event.priceCents(),event.ledgerSeq(),event.orderSeq(),event.reason(),event.occurredAt());
        if(rows!=1)throw new IllegalStateException("Financial event was not persisted");
    }
}
