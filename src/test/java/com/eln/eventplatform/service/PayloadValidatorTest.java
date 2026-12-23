package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.SchemaDtos.SchemaField;
import com.eln.eventplatform.model.FieldType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayloadValidatorTest {
    private final PayloadValidator validator = new PayloadValidator();
    private final ObjectMapper mapper = new ObjectMapper();
    private final List<SchemaField> fields = List.of(
            new SchemaField("orderId", FieldType.STRING, true),
            new SchemaField("amount", FieldType.NUMBER, true),
            new SchemaField("quantity", FieldType.INTEGER, false),
            new SchemaField("paid", FieldType.BOOLEAN, false));

    @Test
    void validPayloadPasses() throws Exception {
        var payload = mapper.readTree(
                "{\"orderId\":\"a1\",\"amount\":10.5,\"quantity\":2,\"paid\":true}");
        assertTrue(validator.validate(payload, fields).isEmpty());
    }

    @Test
    void missingRequiredFieldIsReported() throws Exception {
        var errors = validator.validate(mapper.readTree("{\"amount\":10}"), fields);
        assertEquals(List.of("orderId: required field is missing"), errors);
    }

    @Test
    void nullRequiredFieldIsReported() throws Exception {
        var errors = validator.validate(
                mapper.readTree("{\"orderId\":null,\"amount\":10}"), fields);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("orderId"));
    }

    @Test
    void wrongPrimitiveTypeIsReported() throws Exception {
        var errors = validator.validate(
                mapper.readTree("{\"orderId\":\"a1\",\"amount\":\"ten\"}"), fields);
        assertEquals(List.of("amount: expected NUMBER but got STRING"), errors);
    }

    @Test
    void decimalIsNotAnInteger() throws Exception {
        var errors = validator.validate(mapper.readTree(
                "{\"orderId\":\"a1\",\"amount\":10,\"quantity\":1.5}"), fields);
        assertEquals(List.of("quantity: expected INTEGER but got NUMBER"), errors);
    }

    @Test
    void optionalFieldMayBeAbsentAndExtraFieldsAllowed() throws Exception {
        var payload = mapper.readTree(
                "{\"orderId\":\"a1\",\"amount\":10,\"futureField\":{\"x\":1}}");
        assertTrue(validator.validate(payload, fields).isEmpty());
    }

    @Test
    void nonObjectPayloadIsRejected() throws Exception {
        var errors = validator.validate(mapper.readTree("[1,2,3]"), fields);
        assertEquals(List.of("payload: must be a JSON object"), errors);
    }
}
