package com.aperture.service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

class OwnershipMigrationTest {
    @Test void versionSevenJournalSurvivesIntegrityMigration(){
        var url="jdbc:h2:mem:journalintegritymigration;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url,"sa","").target("7").load().migrate();
        var db=new JdbcTemplate(new DriverManagerDataSource(url,"sa",""));
        db.update("INSERT INTO financial_event(event_type,ledger_seq,occurred_at) VALUES ('DEMO_RESET',6,100)");
        long id=db.queryForObject("SELECT event_id FROM financial_event",Long.class);
        db.update("UPDATE event_projection SET cursor_id=?,processed=1,resets=1,last_reset=? WHERE id=1",id,id);
        Flyway.configure().dataSource(url,"sa","").load().migrate();
        assertEquals(6L,db.queryForObject("SELECT ledger_seq FROM financial_event WHERE event_id=?",Long.class,id));
        assertEquals(id,db.queryForObject("SELECT cursor_id FROM event_projection WHERE id=1",Long.class));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            ()->db.update("INSERT INTO financial_event(event_type,occurred_at) VALUES ('DEMO_RESET',100)"));
    }
    @Test void legacyCheckpointAndEventsSurviveOwnershipBackfill(){
        var url="jdbc:h2:mem:ownershipmigration;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url,"sa","").target("6").load().migrate();
        var db=new JdbcTemplate(new DriverManagerDataSource(url,"sa",""));
        db.update("INSERT INTO financial_event(event_type,ledger_seq,occurred_at) VALUES ('DEMO_RESET',6,100)");
        long event=db.queryForObject("SELECT event_id FROM financial_event",Long.class);
        db.update("UPDATE event_projection SET cursor_id=?,processed=1,resets=1,last_reset=? WHERE id=1",event,event);
        Flyway.configure().dataSource(url,"sa","").load().migrate();
        assertEquals(1,db.queryForObject("SELECT account_id FROM financial_event WHERE event_id=?",Integer.class,event));
        assertEquals(event,db.queryForObject("SELECT cursor_id FROM event_projection WHERE account_id=1",Long.class));
        assertEquals(1L,db.queryForObject("SELECT processed FROM event_projection WHERE account_id=1",Long.class));
    }
}
