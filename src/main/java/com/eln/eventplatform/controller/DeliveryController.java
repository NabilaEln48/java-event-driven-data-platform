package com.eln.eventplatform.controller;

import com.eln.eventplatform.dto.DeliveryDtos.DeliveryResponse;
import com.eln.eventplatform.dto.DeliveryDtos.ProcessRequest;
import com.eln.eventplatform.dto.DeliveryDtos.ProcessResult;
import com.eln.eventplatform.dto.DeliveryDtos.ReplayResult;
import com.eln.eventplatform.model.DeliveryStatus;
import com.eln.eventplatform.service.DeliveryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class DeliveryController {
    private final DeliveryService service;

    public DeliveryController(DeliveryService service) { this.service = service; }

    /** Attempts due deliveries across all topics. Body optional: {"force":true}. */
    @PostMapping("/api/deliveries/process")
    public ProcessResult processAll(@RequestBody(required = false) ProcessRequest request) {
        return service.process(null, request != null && request.forceOrDefault());
    }

    @PostMapping("/api/topics/{topicId}/deliveries/process")
    public ProcessResult processForTopic(@PathVariable Long topicId,
                                         @RequestBody(required = false) ProcessRequest request) {
        return service.process(topicId, request != null && request.forceOrDefault());
    }

    @GetMapping("/api/topics/{topicId}/deliveries")
    public Page<DeliveryResponse> list(@PathVariable Long topicId,
                                       @RequestParam(required = false) DeliveryStatus status,
                                       @PageableDefault(size = 20, sort = "id",
                                               direction = Sort.Direction.DESC) Pageable pageable) {
        return service.listForTopic(topicId, status, pageable);
    }

    @GetMapping("/api/deliveries/{id}")
    public DeliveryResponse get(@PathVariable Long id) { return service.get(id); }

    @GetMapping("/api/topics/{topicId}/dead-letters")
    public List<DeliveryResponse> deadLetters(@PathVariable Long topicId) {
        return service.deadLetters(topicId);
    }

    @PostMapping("/api/dead-letters/{deliveryId}/replay")
    public DeliveryResponse replay(@PathVariable Long deliveryId) {
        return service.replay(deliveryId);
    }

    @PostMapping("/api/topics/{topicId}/dead-letters/replay-all")
    public ReplayResult replayAll(@PathVariable Long topicId) {
        return service.replayAll(topicId);
    }
}
