package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.DeliveryDtos.DeliveryResponse;
import com.eln.eventplatform.dto.EventDtos.EventDetailResponse;
import com.eln.eventplatform.dto.EventDtos.EventRequest;
import com.eln.eventplatform.dto.EventDtos.EventResponse;
import com.eln.eventplatform.exception.ConflictException;
import com.eln.eventplatform.exception.NotFoundException;
import com.eln.eventplatform.exception.PayloadValidationException;
import com.eln.eventplatform.model.Delivery;
import com.eln.eventplatform.model.EventRecord;
import com.eln.eventplatform.model.EventStatus;
import com.eln.eventplatform.model.SchemaVersion;
import com.eln.eventplatform.model.Subscription;
import com.eln.eventplatform.model.SubscriptionStatus;
import com.eln.eventplatform.model.Topic;
import com.eln.eventplatform.model.TopicStatus;
import com.eln.eventplatform.repository.DeliveryRepository;
import com.eln.eventplatform.repository.EventRecordRepository;
import com.eln.eventplatform.repository.SubscriptionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Ingestion: validate against the topic's latest schema (if one is
 * registered; topics without a schema accept any JSON object), assign the
 * next per-topic sequence number, store the event, and fan out one PENDING
 * delivery per ACTIVE subscription.
 */
@Service
public class EventService {
    private final EventRecordRepository events;
    private final SubscriptionRepository subscriptions;
    private final DeliveryRepository deliveries;
    private final TopicService topicService;
    private final SchemaService schemaService;
    private final PayloadValidator validator;
    private final ObjectMapper mapper;

    public EventService(EventRecordRepository events, SubscriptionRepository subscriptions,
                        DeliveryRepository deliveries, TopicService topicService,
                        SchemaService schemaService, PayloadValidator validator,
                        ObjectMapper mapper) {
        this.events = events; this.subscriptions = subscriptions; this.deliveries = deliveries;
        this.topicService = topicService; this.schemaService = schemaService;
        this.validator = validator; this.mapper = mapper;
    }

    @Transactional
    public EventResponse ingest(Long topicId, EventRequest request) {
        Topic topic = topicService.require(topicId);
        if (topic.getStatus() == TopicStatus.PAUSED) {
            throw new ConflictException("Topic is PAUSED and not accepting events: "
                    + topic.getName());
        }
        JsonNode payload = request.payload();
        if (payload == null || !payload.isObject()) {
            throw new PayloadValidationException(List.of("payload: must be a JSON object"));
        }
        Optional<SchemaVersion> schema = schemaService.latestEntity(topicId);
        Integer schemaVersion = null;
        if (schema.isPresent()) {
            List<String> errors = validator.validate(payload, schemaService.parse(schema.get()));
            if (!errors.isEmpty()) {
                throw new PayloadValidationException(errors);
            }
            schemaVersion = schema.get().getVersion();
        }
        EventRecord event = events.save(new EventRecord(topic, topic.allocateSequence(),
                TopicService.blankToNull(request.eventKey()),
                TopicService.blankToNull(request.source()),
                payload.toString(), schemaVersion));
        List<Subscription> active =
                subscriptions.findByTopicIdAndStatus(topicId, SubscriptionStatus.ACTIVE);
        for (Subscription subscription : active) {
            deliveries.save(new Delivery(event, subscription));
        }
        return EventResponse.from(event, payload, active.size());
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> listForTopic(Long topicId, EventStatus status, String source,
                                            String eventKey, Pageable pageable) {
        topicService.require(topicId);
        return events.search(topicId, status, TopicService.blankToNull(source),
                        TopicService.blankToNull(eventKey), pageable)
                .map(e -> EventResponse.from(e, readPayload(e),
                        deliveries.findByEventIdOrderByIdAsc(e.getId()).size()));
    }

    @Transactional(readOnly = true)
    public EventDetailResponse getDetail(Long eventId) {
        EventRecord event = events.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event not found: " + eventId));
        List<DeliveryResponse> eventDeliveries = deliveries.findByEventIdOrderByIdAsc(eventId)
                .stream().map(DeliveryResponse::from).toList();
        return new EventDetailResponse(
                EventResponse.from(event, readPayload(event), eventDeliveries.size()),
                eventDeliveries);
    }

    private JsonNode readPayload(EventRecord event) {
        try {
            return mapper.readTree(event.getPayload());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored payload is not valid JSON", e);
        }
    }
}
