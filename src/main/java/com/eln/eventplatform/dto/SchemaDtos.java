package com.eln.eventplatform.dto;

import com.eln.eventplatform.model.FieldType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class SchemaDtos {
    private SchemaDtos() {}

    public record SchemaField(
            @NotBlank @Size(max = 120) String name,
            @NotNull FieldType type,
            boolean required) {}

    public record SchemaRequest(@NotEmpty @Valid List<SchemaField> fields) {}

    public record SchemaResponse(Long id, Long topicId, String topicName, int version,
                                 List<SchemaField> fields, Instant createdAt) {}
}
