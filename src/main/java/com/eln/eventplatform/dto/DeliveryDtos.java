package com.eln.eventplatform.dto;

import com.eln.eventplatform.model.Delivery;
import com.eln.eventplatform.model.DeliveryStatus;

import java.time.Instant;

public final class DeliveryDtos {
    private DeliveryDtos() {}

    /** force=true ignores nextAttemptAt (useful for demos and tests). */
    public record ProcessRequest(Boolean force) {
        public boolean forceOrDefault() { return Boolean.TRUE.equals(force); }
    }

    public record ProcessResult(int attempted, int delivered, int failed, int deadLettered) {}

    public record ReplayResult(int replayed) {}

    public record DeliveryResponse(Long id, Long eventId, Long topicId, String topicName,
                                   long sequenceNumber, Long subscriptionId, String consumerName,
                                   DeliveryStatus status, int attemptCount, int maxRetries,
                                   Instant nextAttemptAt, Instant lastAttemptAt, Instant deliveredAt,
                                   String lastError, Instant createdAt) {
        public static DeliveryResponse from(Delivery d) {
            return new DeliveryResponse(d.getId(), d.getEvent().getId(),
                    d.getEvent().getTopic().getId(), d.getEvent().getTopic().getName(),
                    d.getEvent().getSequenceNumber(), d.getSubscription().getId(),
                    d.getSubscription().getConsumerName(), d.getStatus(), d.getAttemptCount(),
                    d.getSubscription().getMaxRetries(), d.getNextAttemptAt(), d.getLastAttemptAt(),
                    d.getDeliveredAt(), d.getLastError(), d.getCreatedAt());
        }
    }
}
