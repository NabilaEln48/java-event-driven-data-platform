package com.eln.eventplatform.controller;

import com.eln.eventplatform.dto.StatsDtos.PlatformStats;
import com.eln.eventplatform.dto.StatsDtos.ThroughputResponse;
import com.eln.eventplatform.dto.StatsDtos.TopicStats;
import com.eln.eventplatform.service.StatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatsController {
    private final StatsService service;

    public StatsController(StatsService service) { this.service = service; }

    @GetMapping("/api/stats")
    public PlatformStats platform() { return service.platform(); }

    @GetMapping("/api/topics/{topicId}/stats")
    public TopicStats topic(@PathVariable Long topicId) { return service.forTopic(topicId); }

    @GetMapping("/api/stats/throughput")
    public ThroughputResponse throughput(
            @RequestParam(defaultValue = "day") String granularity,
            @RequestParam(required = false) Long topicId) {
        return service.throughput(granularity, topicId);
    }
}
