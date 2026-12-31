package com.aperture.web;
import com.aperture.service.EventProjectionService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.Map;

@RestController
@RequestMapping("/api/events/projection")
public class EventProjectionController {
    private final EventProjectionService consumer;
    public EventProjectionController(EventProjectionService consumer){this.consumer=consumer;}
    @GetMapping public ResponseEntity<EventProjectionService.Status> status(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(consumer.status());
    }
    @GetMapping("/inspection") public ResponseEntity<EventProjectionService.Inspection> inspection(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(consumer.inspect());
    }
    @GetMapping("/audit") public ResponseEntity<EventProjectionService.Audit> audit(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(consumer.audit());
    }
    @PostMapping("/advance") public ResponseEntity<EventProjectionService.Batch> advance(@RequestParam(defaultValue="100") int limit){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(consumer.advance(limit));
    }
    @ExceptionHandler({IllegalArgumentException.class,MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String,String>> invalid(){
        return ResponseEntity.badRequest().body(Map.of("error","Invalid projection batch limit"));
    }
}
