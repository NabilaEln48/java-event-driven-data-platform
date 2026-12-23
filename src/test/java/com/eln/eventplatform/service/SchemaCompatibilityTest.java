package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.SchemaDtos.SchemaField;
import com.eln.eventplatform.model.FieldType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaCompatibilityTest {
    private final List<SchemaField> v1 = List.of(
            new SchemaField("orderId", FieldType.STRING, true),
            new SchemaField("amount", FieldType.NUMBER, true),
            new SchemaField("note", FieldType.STRING, false));

    @Test
    void addingOptionalFieldIsCompatible() {
        var v2 = List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.NUMBER, true),
                new SchemaField("note", FieldType.STRING, false),
                new SchemaField("currency", FieldType.STRING, false));
        assertTrue(SchemaService.compatibilityViolations(v1, v2).isEmpty());
    }

    @Test
    void removingRequiredFieldIsRejected() {
        var v2 = List.of(new SchemaField("orderId", FieldType.STRING, true));
        var violations = SchemaService.compatibilityViolations(v1, v2);
        assertEquals(1, violations.size());
        assertTrue(violations.get(0).contains("amount"));
    }

    @Test
    void removingOptionalFieldIsCompatible() {
        var v2 = List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.NUMBER, true));
        assertTrue(SchemaService.compatibilityViolations(v1, v2).isEmpty());
    }

    @Test
    void changingFieldTypeIsRejected() {
        var v2 = List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.STRING, true),
                new SchemaField("note", FieldType.STRING, false));
        var violations = SchemaService.compatibilityViolations(v1, v2);
        assertEquals(1, violations.size());
        assertTrue(violations.get(0).contains("amount"));
    }

    @Test
    void addingRequiredFieldIsRejected() {
        var v2 = List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.NUMBER, true),
                new SchemaField("note", FieldType.STRING, false),
                new SchemaField("region", FieldType.STRING, true));
        assertEquals(1, SchemaService.compatibilityViolations(v1, v2).size());
    }

    @Test
    void makingOptionalFieldRequiredIsRejected() {
        var v2 = List.of(
                new SchemaField("orderId", FieldType.STRING, true),
                new SchemaField("amount", FieldType.NUMBER, true),
                new SchemaField("note", FieldType.STRING, true));
        assertEquals(1, SchemaService.compatibilityViolations(v1, v2).size());
    }
}
