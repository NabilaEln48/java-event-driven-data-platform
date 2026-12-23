package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.SchemaDtos.SchemaField;
import com.eln.eventplatform.model.FieldType;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates a JSON payload object against schema field definitions.
 * Extra fields are allowed (forward compatibility); a required field must
 * be present and non-null, and any present field must match its type.
 */
@Component
public class PayloadValidator {

    public List<String> validate(JsonNode payload, List<SchemaField> fields) {
        List<String> errors = new ArrayList<>();
        if (payload == null || !payload.isObject()) {
            errors.add("payload: must be a JSON object");
            return errors;
        }
        for (SchemaField field : fields) {
            JsonNode value = payload.get(field.name());
            if (value == null || value.isNull()) {
                if (field.required()) {
                    errors.add(field.name() + ": required field is missing");
                }
                continue;
            }
            if (!matches(value, field.type())) {
                errors.add(field.name() + ": expected " + field.type()
                        + " but got " + jsonType(value));
            }
        }
        return errors;
    }

    static boolean matches(JsonNode value, FieldType type) {
        return switch (type) {
            case STRING -> value.isTextual();
            case NUMBER -> value.isNumber();
            case INTEGER -> value.isIntegralNumber();
            case BOOLEAN -> value.isBoolean();
            case OBJECT -> value.isObject();
            case ARRAY -> value.isArray();
        };
    }

    static String jsonType(JsonNode value) {
        if (value.isTextual()) return "STRING";
        if (value.isIntegralNumber()) return "INTEGER";
        if (value.isNumber()) return "NUMBER";
        if (value.isBoolean()) return "BOOLEAN";
        if (value.isObject()) return "OBJECT";
        if (value.isArray()) return "ARRAY";
        return value.getNodeType().name();
    }
}
