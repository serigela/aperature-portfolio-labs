package com.aperture.web;

import com.aperture.service.SnapshotStream;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/stream")
public class SnapshotStreamController {
    private final SnapshotStream stream;
    public SnapshotStreamController(SnapshotStream stream){this.stream=stream;}
    @GetMapping(produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> subscribe(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header("X-Accel-Buffering","no").body(stream.subscribe());
    }
}
