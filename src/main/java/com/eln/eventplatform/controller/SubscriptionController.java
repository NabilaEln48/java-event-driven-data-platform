package com.eln.eventplatform.controller;

import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionRequest;
import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionResponse;
import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionUpdateRequest;
import com.eln.eventplatform.service.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class SubscriptionController {
    private final SubscriptionService service;

    public SubscriptionController(SubscriptionService service) { this.service = service; }

    @PostMapping("/api/topics/{topicId}/subscriptions")
    public ResponseEntity<SubscriptionResponse> create(@PathVariable Long topicId,
                                                       @Valid @RequestBody SubscriptionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(topicId, request));
    }

    @GetMapping("/api/topics/{topicId}/subscriptions")
    public List<SubscriptionResponse> list(@PathVariable Long topicId) {
        return service.listForTopic(topicId);
    }

    @GetMapping("/api/subscriptions/{id}")
    public SubscriptionResponse get(@PathVariable Long id) { return service.get(id); }

    @PatchMapping("/api/subscriptions/{id}")
    public SubscriptionResponse update(@PathVariable Long id,
                                       @Valid @RequestBody SubscriptionUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/subscriptions/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
