package com.eln.eventplatform.dto;

import com.eln.eventplatform.model.Topic;
import com.eln.eventplatform.model.TopicStatus;
import jakarta.validation.constraints.*;

import java.time.Instant;

public final class TopicDtos {
    private TopicDtos() {}

    public record TopicRequest(
            @NotBlank @Size(max = 120) @Pattern(regexp = "[A-Za-z0-9._-]+",
                    message = "may contain letters, digits, dot, underscore and hyphen")
            String name,
            @Size(max = 1000) String description,
            @NotNull @Min(1) @Max(3650) Integer retentionDays) {}

    public record TopicUpdateRequest(
            @Size(max = 1000) String description,
            @Min(1) @Max(3650) Integer retentionDays,
            TopicStatus status) {}

    public record TopicResponse(Long id, String name, String description, int retentionDays,
                                TopicStatus status, long nextSequence, Instant createdAt) {
        public static TopicResponse from(Topic t) {
            return new TopicResponse(t.getId(), t.getName(), t.getDescription(), t.getRetentionDays(),
                    t.getStatus(), t.getNextSequence(), t.getCreatedAt());
        }
    }
}
