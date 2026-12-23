package com.eln.eventplatform.controller;

import com.eln.eventplatform.dto.SchemaDtos.SchemaRequest;
import com.eln.eventplatform.dto.SchemaDtos.SchemaResponse;
import com.eln.eventplatform.service.SchemaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/topics/{topicId}/schemas")
public class SchemaController {
    private final SchemaService service;

    public SchemaController(SchemaService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<SchemaResponse> register(@PathVariable Long topicId,
                                                   @Valid @RequestBody SchemaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(topicId, request));
    }

    @GetMapping
    public List<SchemaResponse> list(@PathVariable Long topicId) {
        return service.list(topicId);
    }

    @GetMapping("/latest")
    public SchemaResponse latest(@PathVariable Long topicId) {
        return service.latest(topicId);
    }

    @GetMapping("/{version}")
    public SchemaResponse getVersion(@PathVariable Long topicId, @PathVariable int version) {
        return service.getVersion(topicId, version);
    }
}
