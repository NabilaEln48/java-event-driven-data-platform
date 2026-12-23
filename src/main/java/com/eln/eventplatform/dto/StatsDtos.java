package com.eln.eventplatform.dto;

import java.util.List;
import java.util.Map;

public final class StatsDtos {
    private StatsDtos() {}

    public record PlatformStats(long totalTopics, long activeTopics, long pausedTopics,
                                long totalEvents, long totalSubscriptions, long activeSubscriptions,
                                Map<String, Long> deliveriesByStatus, long deadLetters,
                                Map<String, Long> eventsPerSource) {}

    public record TopicStats(Long topicId, String topicName, String status, long eventsIngested,
                             long subscriptions, Map<String, Long> deliveriesByStatus,
                             long deadLetters, Map<String, Long> eventsPerSource,
                             Integer latestSchemaVersion) {}

    public record ThroughputBucket(String bucket, long events) {}

    public record ThroughputResponse(String granularity, List<ThroughputBucket> buckets) {}
}
