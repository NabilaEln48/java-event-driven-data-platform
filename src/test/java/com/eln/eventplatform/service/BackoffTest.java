package com.eln.eventplatform.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BackoffTest {

    @Test
    void backoffDoublesEachFailedAttempt() {
        assertEquals(10, DeliveryService.backoffSeconds(1));
        assertEquals(20, DeliveryService.backoffSeconds(2));
        assertEquals(40, DeliveryService.backoffSeconds(3));
        assertEquals(80, DeliveryService.backoffSeconds(4));
    }

    @Test
    void backoffIsCapped() {
        assertEquals(3600, DeliveryService.backoffSeconds(30));
    }
}
