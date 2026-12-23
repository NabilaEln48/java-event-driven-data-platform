package com.eln.eventplatform.controller;

import com.eln.eventplatform.dto.EventDtos.EventDetailResponse;
import com.eln.eventplatform.dto.EventDtos.EventRequest;
import com.eln.eventplatform.dto.EventDtos.EventResponse;
import com.eln.eventplatform.model.EventStatus;
import com.eln.eventplatform.service.EventService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class EventController {
    private final EventService service;

    public EventController(EventService service) { this.service = service; }

    @PostMapping("/api/topics/{topicId}/events")
    public ResponseEntity<EventResponse> ingest(@PathVariable Long topicId,
                                                @Valid @RequestBody EventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.ingest(topicId, request));
    }

    @GetMapping("/api/topics/{topicId}/events")
    public Page<EventResponse> list(@PathVariable Long topicId,
                                    @RequestParam(required = false) EventStatus status,
                                    @RequestParam(required = false) String source,
                                    @RequestParam(required = false) String eventKey,
                                    @PageableDefault(size = 20, sort = "sequenceNumber",
                                            direction = Sort.Direction.DESC) Pageable pageable) {
        return service.listForTopic(topicId, status, source, eventKey, pageable);
    }

    @GetMapping("/api/events/{eventId}")
    public EventDetailResponse get(@PathVariable Long eventId) {
        return service.getDetail(eventId);
    }
}
