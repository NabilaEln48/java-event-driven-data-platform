package com.eln.eventplatform.exception;

import java.util.List;

/** Event payload failed schema validation; carries field-level errors (422). */
public class PayloadValidationException extends RuntimeException {
    private final List<String> fieldErrors;

    public PayloadValidationException(List<String> fieldErrors) {
        super("Payload failed schema validation: " + String.join("; ", fieldErrors));
        this.fieldErrors = List.copyOf(fieldErrors);
    }
    public List<String> getFieldErrors() { return fieldErrors; }
}
