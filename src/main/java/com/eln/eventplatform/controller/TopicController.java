package com.eln.eventplatform.controller;

import com.eln.eventplatform.dto.TopicDtos.TopicRequest;
import com.eln.eventplatform.dto.TopicDtos.TopicResponse;
import com.eln.eventplatform.dto.TopicDtos.TopicUpdateRequest;
import com.eln.eventplatform.model.TopicStatus;
import com.eln.eventplatform.service.TopicService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/topics")
public class TopicController {
    private final TopicService service;

    public TopicController(TopicService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<TopicResponse> create(@Valid @RequestBody TopicRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public Page<TopicResponse> list(@RequestParam(required = false) String search,
                                    @RequestParam(required = false) TopicStatus status,
                                    @PageableDefault(size = 20, sort = "name",
                                            direction = Sort.Direction.ASC) Pageable pageable) {
        return service.list(search, status, pageable);
    }

    @GetMapping("/{id}")
    public TopicResponse get(@PathVariable Long id) { return service.get(id); }

    @PatchMapping("/{id}")
    public TopicResponse update(@PathVariable Long id,
                                @Valid @RequestBody TopicUpdateRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/pause")
    public TopicResponse pause(@PathVariable Long id) {
        return service.setStatus(id, TopicStatus.PAUSED);
    }

    @PostMapping("/{id}/activate")
    public TopicResponse activate(@PathVariable Long id) {
        return service.setStatus(id, TopicStatus.ACTIVE);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
