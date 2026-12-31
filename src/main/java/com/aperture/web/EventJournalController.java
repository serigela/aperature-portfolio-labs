package com.aperture.web;

import com.aperture.domain.JournalEvent;
import com.aperture.service.EventJournal;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
public class EventJournalController {
    private final EventJournal journal;
    public EventJournalController(EventJournal journal){this.journal=journal;}
    @GetMapping
    public ResponseEntity<EventJournal.ReplayPage> replay(@RequestParam(defaultValue="0") long afterId,
        @RequestParam(defaultValue="50") int limit,@RequestParam(required=false) JournalEvent.Type type,
        @RequestParam(required=false) Long throughId){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(journal.replay(afterId,limit,type,throughId));
    }
    @GetMapping("/recent")
    public ResponseEntity<EventJournal.RecentPage> recent(@RequestParam(required=false) Long beforeId,
        @RequestParam(defaultValue="50") int limit,@RequestParam(required=false) JournalEvent.Type type){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(journal.recent(beforeId,limit,type));
    }
    @ExceptionHandler({IllegalArgumentException.class,MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String,String>> invalid(){
        return ResponseEntity.badRequest().body(Map.of("error","Invalid event cursor, type or page limit"));
    }
}
