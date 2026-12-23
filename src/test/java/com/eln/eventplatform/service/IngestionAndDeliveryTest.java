package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.EventDtos.EventRequest;
import com.eln.eventplatform.dto.SchemaDtos.SchemaField;
import com.eln.eventplatform.dto.SchemaDtos.SchemaRequest;
import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionRequest;
import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionUpdateRequest;
import com.eln.eventplatform.dto.TopicDtos.TopicRequest;
import com.eln.eventplatform.exception.ConflictException;
import com.eln.eventplatform.exception.PayloadValidationException;
import com.eln.eventplatform.model.DeliveryStatus;
import com.eln.eventplatform.model.FieldType;
import com.eln.eventplatform.model.SubscriptionStatus;
import com.eln.eventplatform.model.TopicStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class IngestionAndDeliveryTest {
    @Autowired TopicService topicService;
    @Autowired SchemaService schemaService;
    @Autowired SubscriptionService subscriptionService;
    @Autowired EventService eventService;
    @Autowired DeliveryService deliveryService;
    @Autowired StatsService statsService;
    @Autowired ObjectMapper mapper;

    private Long newTopic(String name) {
        Long topicId = topicService.create(new TopicRequest(name, "test topic", 7)).id();
        schemaService.register(topicId, new SchemaRequest(List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.NUMBER, true))));
        return topicId;
    }

    private EventRequest event(String json, String key, String source) throws Exception {
        return new EventRequest(mapper.readTree(json), key, source);
    }

    @Test
    void sequenceNumbersIncrementPerTopic() throws Exception {
        Long topicId = newTopic("seq-topic");
        var first = eventService.ingest(topicId,
                event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc"));
        var second = eventService.ingest(topicId,
                event("{\"orderId\":\"b\",\"amount\":2}", "b", "svc"));
        assertEquals(1, first.sequenceNumber());
        assertEquals(2, second.sequenceNumber());
        assertEquals(1, first.schemaVersion());
    }

    @Test
    void invalidPayloadIsRejectedWithFieldErrors() {
        Long topicId = newTopic("invalid-topic");
        var ex = assertThrows(PayloadValidationException.class, () -> eventService.ingest(topicId,
                event("{\"amount\":\"lots\"}", "x", "svc")));
        assertEquals(2, ex.getFieldErrors().size());
        assertEquals(0, statsService.forTopic(topicId).eventsIngested());
    }

    @Test
    void pausedTopicRejectsIngestion() throws Exception {
        Long topicId = newTopic("paused-topic");
        topicService.setStatus(topicId, TopicStatus.PAUSED);
        assertThrows(ConflictException.class, () -> eventService.ingest(topicId,
                event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc")));
        topicService.setStatus(topicId, TopicStatus.ACTIVE);
        assertEquals(1, eventService.ingest(topicId,
                event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc")).sequenceNumber());
    }

    @Test
    void fanOutCreatesDeliveryPerActiveSubscriptionOnly() throws Exception {
        Long topicId = newTopic("fanout-topic");
        subscriptionService.create(topicId, new SubscriptionRequest("active-one", 3, false, 0));
        Long pausedId = subscriptionService.create(topicId,
                new SubscriptionRequest("paused-one", 3, false, 0)).id();
        subscriptionService.update(pausedId, new SubscriptionUpdateRequest(
                null, SubscriptionStatus.PAUSED, null, null));
        var ingested = eventService.ingest(topicId,
                event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc"));
        assertEquals(1, ingested.deliveryCount());
        var detail = eventService.getDetail(ingested.id());
        assertEquals(1, detail.deliveries().size());
        assertEquals("active-one", detail.deliveries().get(0).consumerName());
        assertEquals(DeliveryStatus.PENDING, detail.deliveries().get(0).status());
    }

    @Test
    void successfulDeliveryIsMarkedDelivered() throws Exception {
        Long topicId = newTopic("deliver-topic");
        subscriptionService.create(topicId, new SubscriptionRequest("consumer", 3, false, 0));
        eventService.ingest(topicId, event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc"));
        var result = deliveryService.process(topicId, false);
        assertEquals(1, result.attempted());
        assertEquals(1, result.delivered());
        var delivery = deliveryService.listForTopic(topicId, null, PageRequest.of(0, 10))
                .getContent().get(0);
        assertEquals(DeliveryStatus.DELIVERED, delivery.status());
        assertEquals(1, delivery.attemptCount());
        assertNotNull(delivery.deliveredAt());
    }

    @Test
    void failingDeliveryBacksOffThenDeadLettersAfterRetries() throws Exception {
        Long topicId = newTopic("retry-topic");
        subscriptionService.create(topicId, new SubscriptionRequest("broken", 2, true, 0));
        eventService.ingest(topicId, event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc"));

        var first = deliveryService.process(topicId, false);
        assertEquals(1, first.failed());
        var afterFirst = deliveryService.listForTopic(topicId, null, PageRequest.of(0, 10))
                .getContent().get(0);
        assertEquals(DeliveryStatus.FAILED, afterFirst.status());
        assertEquals(1, afterFirst.attemptCount());
        assertTrue(afterFirst.nextAttemptAt().isAfter(Instant.now().plusSeconds(5)),
                "next attempt should be backed off, not immediate");

        // Not due yet without force.
        assertEquals(0, deliveryService.process(topicId, false).attempted());

        // Force the remaining attempts: 1 initial + 2 retries = 3 total.
        assertEquals(1, deliveryService.process(topicId, true).failed());
        var third = deliveryService.process(topicId, true);
        assertEquals(1, third.deadLettered());
        var dead = deliveryService.deadLetters(topicId);
        assertEquals(1, dead.size());
        assertEquals(3, dead.get(0).attemptCount());
        assertNull(dead.get(0).nextAttemptAt());
    }

    @Test
    void flakyConsumerRecoversWithinRetries() throws Exception {
        Long topicId = newTopic("flaky-topic");
        subscriptionService.create(topicId, new SubscriptionRequest("flaky", 3, false, 2));
        eventService.ingest(topicId, event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc"));
        assertEquals(1, deliveryService.process(topicId, true).failed());
        assertEquals(1, deliveryService.process(topicId, true).failed());
        assertEquals(1, deliveryService.process(topicId, true).delivered());
    }

    @Test
    void deadLetterReplayResetsAndCanDeliver() throws Exception {
        Long topicId = newTopic("dlq-topic");
        Long subscriptionId = subscriptionService.create(topicId,
                new SubscriptionRequest("broken", 0, true, 0)).id();
        eventService.ingest(topicId, event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc"));
        assertEquals(1, deliveryService.process(topicId, true).deadLettered());

        Long deliveryId = deliveryService.deadLetters(topicId).get(0).id();
        var replayed = deliveryService.replay(deliveryId);
        assertEquals(DeliveryStatus.PENDING, replayed.status());
        assertEquals(0, replayed.attemptCount());
        assertTrue(deliveryService.deadLetters(topicId).isEmpty());

        // Consumer fixed, then the replayed delivery succeeds.
        subscriptionService.update(subscriptionId, new SubscriptionUpdateRequest(
                null, null, false, null));
        assertEquals(1, deliveryService.process(topicId, true).delivered());
    }

    @Test
    void replayAllAndReplayOfNonDeadLetter() throws Exception {
        Long topicId = newTopic("dlq-all-topic");
        subscriptionService.create(topicId, new SubscriptionRequest("broken", 0, true, 0));
        eventService.ingest(topicId, event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc"));
        eventService.ingest(topicId, event("{\"orderId\":\"b\",\"amount\":2}", "b", "svc"));
        deliveryService.process(topicId, true);
        assertEquals(2, deliveryService.deadLetters(topicId).size());
        assertEquals(2, deliveryService.replayAll(topicId).replayed());
        assertTrue(deliveryService.deadLetters(topicId).isEmpty());

        Long pendingId = deliveryService.listForTopic(topicId, DeliveryStatus.PENDING,
                PageRequest.of(0, 10)).getContent().get(0).id();
        assertThrows(ConflictException.class, () -> deliveryService.replay(pendingId));
    }

    @Test
    void schemaVersionsIncrementAndIncompatibleChangeConflicts() {
        Long topicId = newTopic("schema-topic");
        var v2 = schemaService.register(topicId, new SchemaRequest(List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.NUMBER, true),
                new SchemaField("currency", FieldType.STRING, false))));
        assertEquals(2, v2.version());
        assertEquals(2, schemaService.latest(topicId).version());
        assertThrows(ConflictException.class, () -> schemaService.register(topicId,
                new SchemaRequest(List.of(new SchemaField("orderId", FieldType.STRING, true)))));
        assertEquals(2, schemaService.list(topicId).size());
    }

    @Test
    void eventLogFiltersAndTopicStats() throws Exception {
        Long topicId = newTopic("stats-topic");
        subscriptionService.create(topicId, new SubscriptionRequest("consumer", 1, false, 0));
        eventService.ingest(topicId, event("{\"orderId\":\"a\",\"amount\":1}", "a", "svc-a"));
        eventService.ingest(topicId, event("{\"orderId\":\"b\",\"amount\":2}", "b", "svc-b"));
        deliveryService.process(topicId, false);

        assertEquals(1, eventService.listForTopic(topicId, null, "svc-a", null,
                PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, eventService.listForTopic(topicId, null, null, "b",
                PageRequest.of(0, 10)).getTotalElements());

        var stats = statsService.forTopic(topicId);
        assertEquals(2, stats.eventsIngested());
        assertEquals(2L, stats.deliveriesByStatus().get("DELIVERED"));
        assertEquals(0, stats.deadLetters());
        assertEquals(1L, stats.eventsPerSource().get("svc-a"));

        var throughput = statsService.throughput("day", topicId);
        assertEquals(1, throughput.buckets().size());
        assertEquals(2, throughput.buckets().get(0).events());
    }
}
