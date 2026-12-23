package com.eln.eventplatform.dto;

import com.eln.eventplatform.model.Subscription;
import com.eln.eventplatform.model.SubscriptionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class SubscriptionDtos {
    private SubscriptionDtos() {}

    /**
     * simulateFailure / failFirstAttempts control the simulated consumer:
     * every attempt fails, or only the first N attempts fail.
     */
    public record SubscriptionRequest(
            @NotBlank @Size(max = 160) String consumerName,
            @Min(0) @Max(20) Integer maxRetries,
            Boolean simulateFailure,
            @Min(0) @Max(20) Integer failFirstAttempts) {}

    public record SubscriptionUpdateRequest(
            @Min(0) @Max(20) Integer maxRetries,
            SubscriptionStatus status,
            Boolean simulateFailure,
            @Min(0) @Max(20) Integer failFirstAttempts) {}

    public record SubscriptionResponse(Long id, Long topicId, String topicName, String consumerName,
                                       int maxRetries, SubscriptionStatus status,
                                       boolean simulateFailure, int failFirstAttempts,
                                       Instant createdAt) {
        public static SubscriptionResponse from(Subscription s) {
            return new SubscriptionResponse(s.getId(), s.getTopic().getId(), s.getTopic().getName(),
                    s.getConsumerName(), s.getMaxRetries(), s.getStatus(), s.isSimulateFailure(),
                    s.getFailFirstAttempts(), s.getCreatedAt());
        }
    }
}
