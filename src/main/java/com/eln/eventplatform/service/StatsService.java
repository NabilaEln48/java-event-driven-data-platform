package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.StatsDtos.PlatformStats;
import com.eln.eventplatform.dto.StatsDtos.ThroughputBucket;
import com.eln.eventplatform.dto.StatsDtos.ThroughputResponse;
import com.eln.eventplatform.dto.StatsDtos.TopicStats;
import com.eln.eventplatform.model.DeliveryStatus;
import com.eln.eventplatform.model.EventRecord;
import com.eln.eventplatform.model.SubscriptionStatus;
import com.eln.eventplatform.model.Topic;
import com.eln.eventplatform.model.TopicStatus;
import com.eln.eventplatform.repository.DeliveryRepository;
import com.eln.eventplatform.repository.EventRecordRepository;
import com.eln.eventplatform.repository.SchemaVersionRepository;
import com.eln.eventplatform.repository.SubscriptionRepository;
import com.eln.eventplatform.repository.TopicRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class StatsService {
    private final TopicRepository topics;
    private final EventRecordRepository events;
    private final SubscriptionRepository subscriptions;
    private final DeliveryRepository deliveries;
    private final SchemaVersionRepository schemas;
    private final TopicService topicService;

    public StatsService(TopicRepository topics, EventRecordRepository events,
                        SubscriptionRepository subscriptions, DeliveryRepository deliveries,
                        SchemaVersionRepository schemas, TopicService topicService) {
        this.topics = topics; this.events = events; this.subscriptions = subscriptions;
        this.deliveries = deliveries; this.schemas = schemas; this.topicService = topicService;
    }

    @Transactional(readOnly = true)
    public PlatformStats platform() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (DeliveryStatus status : DeliveryStatus.values()) {
            byStatus.put(status.name(), deliveries.countByStatus(status));
        }
        return new PlatformStats(topics.count(), topics.countByStatus(TopicStatus.ACTIVE),
                topics.countByStatus(TopicStatus.PAUSED), events.count(), subscriptions.count(),
                subscriptions.countByStatus(SubscriptionStatus.ACTIVE), byStatus,
                byStatus.get(DeliveryStatus.DEAD_LETTER.name()), sourceMap(events.countBySource()));
    }

    @Transactional(readOnly = true)
    public TopicStats forTopic(Long topicId) {
        Topic topic = topicService.require(topicId);
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (DeliveryStatus status : DeliveryStatus.values()) {
            byStatus.put(status.name(), deliveries.countByEventTopicIdAndStatus(topicId, status));
        }
        Integer latestSchema = schemas.findFirstByTopicIdOrderByVersionDesc(topicId)
                .map(s -> s.getVersion()).orElse(null);
        return new TopicStats(topic.getId(), topic.getName(), topic.getStatus().name(),
                events.countByTopicId(topicId), subscriptions.countByTopicId(topicId), byStatus,
                byStatus.get(DeliveryStatus.DEAD_LETTER.name()),
                sourceMap(events.countBySourceForTopic(topicId)), latestSchema);
    }

    /** Events bucketed by UTC hour (yyyy-MM-dd'T'HH) or day (yyyy-MM-dd). */
    @Transactional(readOnly = true)
    public ThroughputResponse throughput(String granularity, Long topicId) {
        String g = granularity == null ? "day" : granularity.toLowerCase();
        if (!g.equals("hour") && !g.equals("day")) {
            throw new IllegalArgumentException("granularity must be 'hour' or 'day'");
        }
        if (topicId != null) topicService.require(topicId);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(
                g.equals("hour") ? "yyyy-MM-dd'T'HH" : "yyyy-MM-dd").withZone(ZoneOffset.UTC);
        List<EventRecord> all = topicId == null ? events.findAll() : events.findByTopicId(topicId);
        Map<String, Long> buckets = new TreeMap<>();
        for (EventRecord event : all) {
            buckets.merge(formatter.format(event.getReceivedAt()), 1L, Long::sum);
        }
        List<ThroughputBucket> result = buckets.entrySet().stream()
                .map(e -> new ThroughputBucket(e.getKey(), e.getValue())).toList();
        return new ThroughputResponse(g, result);
    }

    private Map<String, Long> sourceMap(List<Object[]> rows) {
        Map<String, Long> map = new TreeMap<>();
        for (Object[] row : rows) {
            map.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        return map;
    }
}
