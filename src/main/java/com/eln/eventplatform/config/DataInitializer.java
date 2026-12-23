package com.eln.eventplatform.config;

import com.eln.eventplatform.dto.EventDtos.EventRequest;
import com.eln.eventplatform.dto.SchemaDtos.SchemaField;
import com.eln.eventplatform.dto.SchemaDtos.SchemaRequest;
import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionRequest;
import com.eln.eventplatform.dto.TopicDtos.TopicRequest;
import com.eln.eventplatform.model.FieldType;
import com.eln.eventplatform.repository.TopicRepository;
import com.eln.eventplatform.service.DeliveryService;
import com.eln.eventplatform.service.EventService;
import com.eln.eventplatform.service.SchemaService;
import com.eln.eventplatform.service.SubscriptionService;
import com.eln.eventplatform.service.TopicService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds a demo topic (order-events) with schema v1, two subscriptions and a
 * few events on first start so the API shows data immediately, then runs one
 * delivery pass. All values are illustrative sample data.
 */
@Component
public class DataInitializer implements CommandLineRunner {
    private final TopicRepository topics;
    private final TopicService topicService;
    private final SchemaService schemaService;
    private final SubscriptionService subscriptionService;
    private final EventService eventService;
    private final DeliveryService deliveryService;
    private final ObjectMapper mapper;

    public DataInitializer(TopicRepository topics, TopicService topicService,
                           SchemaService schemaService, SubscriptionService subscriptionService,
                           EventService eventService, DeliveryService deliveryService,
                           ObjectMapper mapper) {
        this.topics = topics; this.topicService = topicService; this.schemaService = schemaService;
        this.subscriptionService = subscriptionService; this.eventService = eventService;
        this.deliveryService = deliveryService; this.mapper = mapper;
    }

    @Override
    public void run(String... args) throws Exception {
        if (topics.count() > 0) return;

        Long topicId = topicService.create(new TopicRequest("order-events",
                "Demo topic: order lifecycle events from the checkout service", 30)).id();
        schemaService.register(topicId, new SchemaRequest(List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.NUMBER, true),
                new SchemaField("currency", FieldType.STRING, false))));
        subscriptionService.create(topicId,
                new SubscriptionRequest("billing-consumer", 3, false, 0));
        subscriptionService.create(topicId,
                new SubscriptionRequest("analytics-consumer", 5, false, 0));

        eventService.ingest(topicId, new EventRequest(
                mapper.readTree("{\"orderId\":\"ord-1001\",\"amount\":59.99,\"currency\":\"CAD\"}"),
                "ord-1001", "checkout-service"));
        eventService.ingest(topicId, new EventRequest(
                mapper.readTree("{\"orderId\":\"ord-1002\",\"amount\":129.50,\"currency\":\"CAD\"}"),
                "ord-1002", "checkout-service"));
        eventService.ingest(topicId, new EventRequest(
                mapper.readTree("{\"orderId\":\"ord-1003\",\"amount\":19.00}"),
                "ord-1003", "mobile-app"));

        deliveryService.process(topicId, false);
    }
}
