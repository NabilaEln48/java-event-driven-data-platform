package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.TopicDtos.TopicRequest;
import com.eln.eventplatform.dto.TopicDtos.TopicResponse;
import com.eln.eventplatform.dto.TopicDtos.TopicUpdateRequest;
import com.eln.eventplatform.exception.ConflictException;
import com.eln.eventplatform.exception.NotFoundException;
import com.eln.eventplatform.model.Topic;
import com.eln.eventplatform.model.TopicStatus;
import com.eln.eventplatform.repository.DeliveryRepository;
import com.eln.eventplatform.repository.EventRecordRepository;
import com.eln.eventplatform.repository.SchemaVersionRepository;
import com.eln.eventplatform.repository.SubscriptionRepository;
import com.eln.eventplatform.repository.TopicRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TopicService {
    private final TopicRepository topics;
    private final SchemaVersionRepository schemas;
    private final EventRecordRepository events;
    private final SubscriptionRepository subscriptions;
    private final DeliveryRepository deliveries;

    public TopicService(TopicRepository topics, SchemaVersionRepository schemas,
                        EventRecordRepository events, SubscriptionRepository subscriptions,
                        DeliveryRepository deliveries) {
        this.topics = topics; this.schemas = schemas; this.events = events;
        this.subscriptions = subscriptions; this.deliveries = deliveries;
    }

    @Transactional
    public TopicResponse create(TopicRequest request) {
        if (topics.existsByNameIgnoreCase(request.name())) {
            throw new ConflictException("Topic already exists: " + request.name());
        }
        Topic topic = topics.save(new Topic(request.name(), request.description(), request.retentionDays()));
        return TopicResponse.from(topic);
    }

    @Transactional(readOnly = true)
    public Page<TopicResponse> list(String search, TopicStatus status, Pageable pageable) {
        return topics.search(blankToNull(search), status, pageable).map(TopicResponse::from);
    }

    @Transactional(readOnly = true)
    public TopicResponse get(Long id) {
        return TopicResponse.from(require(id));
    }

    @Transactional
    public TopicResponse update(Long id, TopicUpdateRequest request) {
        Topic topic = require(id);
        if (request.description() != null) topic.setDescription(request.description());
        if (request.retentionDays() != null) topic.setRetentionDays(request.retentionDays());
        if (request.status() != null) topic.setStatus(request.status());
        return TopicResponse.from(topic);
    }

    @Transactional
    public TopicResponse setStatus(Long id, TopicStatus status) {
        Topic topic = require(id);
        topic.setStatus(status);
        return TopicResponse.from(topic);
    }

    /** Deletes the topic with its schemas, events, subscriptions and deliveries. */
    @Transactional
    public void delete(Long id) {
        Topic topic = require(id);
        deliveries.deleteByTopicId(id);
        events.deleteByTopicId(id);
        subscriptions.deleteByTopicId(id);
        schemas.deleteByTopicId(id);
        topics.delete(topic);
    }

    public Topic require(Long id) {
        return topics.findById(id)
                .orElseThrow(() -> new NotFoundException("Topic not found: " + id));
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
