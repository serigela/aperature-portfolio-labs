package com.aperture.web;
import com.aperture.service.EventProjectionService;
import com.aperture.service.EventProjectionWorker;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.Map;

@RestController
@RequestMapping("/api/events/projection")
public class EventProjectionController {
    private final EventProjectionService consumer;
    private final EventProjectionWorker worker;
    public EventProjectionController(EventProjectionService consumer,EventProjectionWorker worker){
        this.consumer=consumer;this.worker=worker;
    }
    @GetMapping public ResponseEntity<EventProjectionService.Status> status(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(consumer.status());
    }
    public record InspectionResponse(EventProjectionService.Status status,EventProjectionService.Audit audit,
        EventProjectionWorker.View worker){}
    @GetMapping("/inspection") public ResponseEntity<InspectionResponse> inspection(){
        var snapshot=consumer.inspect();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(new InspectionResponse(snapshot.status(),snapshot.audit(),worker.view()));
    }
    @GetMapping("/worker") public ResponseEntity<EventProjectionWorker.View> worker(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(worker.view());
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
