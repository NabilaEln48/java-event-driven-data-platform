package com.eln.eventplatform.dto;

import com.eln.eventplatform.model.EventRecord;
import com.eln.eventplatform.model.EventStatus;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class EventDtos {
    private EventDtos() {}

    /** Payload is a JSON object, validated against the topic's latest schema. */
    public record EventRequest(
            @NotNull JsonNode payload,
            @Size(max = 255) String eventKey,
            @Size(max = 255) String source) {}

    public record EventResponse(Long id, Long topicId, String topicName, long sequenceNumber,
                                String eventKey, String source, JsonNode payload,
                                EventStatus status, Integer schemaVersion, Instant receivedAt,
                                int deliveryCount) {
        public static EventResponse from(EventRecord e, JsonNode payload, int deliveryCount) {
            return new EventResponse(e.getId(), e.getTopic().getId(), e.getTopic().getName(),
                    e.getSequenceNumber(), e.getEventKey(), e.getSource(), payload,
                    e.getStatus(), e.getSchemaVersion(), e.getReceivedAt(), deliveryCount);
        }
    }

    public record EventDetailResponse(EventResponse event,
                                      List<DeliveryDtos.DeliveryResponse> deliveries) {}
}
