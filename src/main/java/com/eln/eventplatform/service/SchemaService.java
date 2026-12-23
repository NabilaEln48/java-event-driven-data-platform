package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.SchemaDtos.SchemaField;
import com.eln.eventplatform.dto.SchemaDtos.SchemaRequest;
import com.eln.eventplatform.dto.SchemaDtos.SchemaResponse;
import com.eln.eventplatform.exception.ConflictException;
import com.eln.eventplatform.exception.NotFoundException;
import com.eln.eventplatform.model.SchemaVersion;
import com.eln.eventplatform.model.Topic;
import com.eln.eventplatform.repository.SchemaVersionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Versioned schema registry. Compatibility is backward-compatible evolution:
 * a new version may add optional fields (and drop optional fields), but
 * removing a required field, changing a field's type, adding a required
 * field, or making an optional field required is rejected with 409.
 */
@Service
public class SchemaService {
    private final SchemaVersionRepository schemas;
    private final TopicService topicService;
    private final ObjectMapper mapper;

    public SchemaService(SchemaVersionRepository schemas, TopicService topicService,
                         ObjectMapper mapper) {
        this.schemas = schemas; this.topicService = topicService; this.mapper = mapper;
    }

    @Transactional
    public SchemaResponse register(Long topicId, SchemaRequest request) {
        Topic topic = topicService.require(topicId);
        List<SchemaField> fields = request.fields();
        Set<String> seen = new HashSet<>();
        for (SchemaField field : fields) {
            if (!seen.add(field.name())) {
                throw new IllegalArgumentException("Duplicate schema field: " + field.name());
            }
        }
        Optional<SchemaVersion> latest = schemas.findFirstByTopicIdOrderByVersionDesc(topicId);
        int nextVersion = 1;
        if (latest.isPresent()) {
            List<String> violations = compatibilityViolations(parse(latest.get()), fields);
            if (!violations.isEmpty()) {
                throw new ConflictException("Incompatible schema change: "
                        + String.join("; ", violations));
            }
            nextVersion = latest.get().getVersion() + 1;
        }
        SchemaVersion saved = schemas.save(new SchemaVersion(topic, nextVersion, write(fields)));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SchemaResponse> list(Long topicId) {
        topicService.require(topicId);
        return schemas.findByTopicIdOrderByVersionAsc(topicId).stream()
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SchemaResponse latest(Long topicId) {
        topicService.require(topicId);
        return schemas.findFirstByTopicIdOrderByVersionDesc(topicId)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("No schema registered for topic " + topicId));
    }

    @Transactional(readOnly = true)
    public SchemaResponse getVersion(Long topicId, int version) {
        topicService.require(topicId);
        return schemas.findByTopicIdAndVersion(topicId, version)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException(
                        "Schema version " + version + " not found for topic " + topicId));
    }

    /** Latest schema entity for ingestion, if one exists. */
    @Transactional(readOnly = true)
    public Optional<SchemaVersion> latestEntity(Long topicId) {
        return schemas.findFirstByTopicIdOrderByVersionDesc(topicId);
    }

    public List<SchemaField> parse(SchemaVersion schema) {
        try {
            return mapper.readValue(schema.getFieldsJson(), new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored schema is not valid JSON", e);
        }
    }

    public SchemaResponse toResponse(SchemaVersion schema) {
        return new SchemaResponse(schema.getId(), schema.getTopic().getId(),
                schema.getTopic().getName(), schema.getVersion(), parse(schema),
                schema.getCreatedAt());
    }

    private String write(List<SchemaField> fields) {
        try {
            return mapper.writeValueAsString(fields);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize schema fields", e);
        }
    }

    /** Pure compatibility check, unit-tested directly. */
    public static List<String> compatibilityViolations(List<SchemaField> oldFields,
                                                       List<SchemaField> newFields) {
        List<String> violations = new ArrayList<>();
        Map<String, SchemaField> oldByName = oldFields.stream()
                .collect(Collectors.toMap(SchemaField::name, Function.identity()));
        Map<String, SchemaField> newByName = newFields.stream()
                .collect(Collectors.toMap(SchemaField::name, Function.identity()));

        for (SchemaField oldField : oldFields) {
            SchemaField newField = newByName.get(oldField.name());
            if (newField == null) {
                if (oldField.required()) {
                    violations.add("removing required field '" + oldField.name() + "'");
                }
                continue;
            }
            if (newField.type() != oldField.type()) {
                violations.add("changing type of field '" + oldField.name() + "' from "
                        + oldField.type() + " to " + newField.type());
            }
            if (!oldField.required() && newField.required()) {
                violations.add("making optional field '" + oldField.name() + "' required");
            }
        }
        for (SchemaField newField : newFields) {
            if (!oldByName.containsKey(newField.name()) && newField.required()) {
                violations.add("adding required field '" + newField.name()
                        + "' (new fields must be optional)");
            }
        }
        return violations;
    }
}
