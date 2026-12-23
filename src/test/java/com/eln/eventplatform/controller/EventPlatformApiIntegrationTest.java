package com.eln.eventplatform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EventPlatformApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private long idOf(MvcResult result) throws Exception {
        JsonNode node = mapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    @Test
    void endToEndIngestProcessDeadLetterReplay() throws Exception {
        MvcResult topic = mvc.perform(post("/api/topics")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"api-orders\",\"description\":\"api test\","
                                + "\"retentionDays\":14}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        long topicId = idOf(topic);

        mvc.perform(post("/api/topics/{id}/schemas", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fields\":["
                                + "{\"name\":\"orderId\",\"type\":\"STRING\",\"required\":true},"
                                + "{\"name\":\"amount\",\"type\":\"NUMBER\",\"required\":true}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1));

        // Incompatible schema change -> 409.
        mvc.perform(post("/api/topics/{id}/schemas", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fields\":["
                                + "{\"name\":\"orderId\",\"type\":\"STRING\",\"required\":true}]}"))
                .andExpect(status().isConflict());

        // Simulated always-failing consumer, no retries.
        MvcResult subscription = mvc.perform(post("/api/topics/{id}/subscriptions", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consumerName\":\"api-consumer\",\"maxRetries\":0,"
                                + "\"simulateFailure\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        long subscriptionId = idOf(subscription);

        // Invalid event -> 422 with field errors.
        mvc.perform(post("/api/topics/{id}/events", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"amount\":\"lots\"},\"source\":\"api-test\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fieldErrors", hasSize(2)));

        MvcResult ingested = mvc.perform(post("/api/topics/{id}/events", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"orderId\":\"ord-1\",\"amount\":42.5},"
                                + "\"eventKey\":\"ord-1\",\"source\":\"api-test\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sequenceNumber").value(1))
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.deliveryCount").value(1))
                .andReturn();
        long eventId = idOf(ingested);

        mvc.perform(post("/api/topics/{id}/deliveries/process", topicId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"force\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deadLettered").value(1));

        MvcResult deadLetters = mvc.perform(get("/api/topics/{id}/dead-letters", topicId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("DEAD_LETTER"))
                .andReturn();
        long deliveryId = mapper.readTree(deadLetters.getResponse().getContentAsString())
                .get(0).get("id").asLong();

        // Fix the consumer, replay the dead letter, process again.
        mvc.perform(patch("/api/subscriptions/{id}", subscriptionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulateFailure\":false}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/dead-letters/{id}/replay", deliveryId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.attemptCount").value(0));
        mvc.perform(post("/api/deliveries/process")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"force\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delivered").value(greaterThanOrEqualTo(1)));

        mvc.perform(get("/api/events/{id}", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.sequenceNumber").value(1))
                .andExpect(jsonPath("$.deliveries[0].status").value("DELIVERED"));

        mvc.perform(get("/api/topics/{id}/stats", topicId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventsIngested").value(1))
                .andExpect(jsonPath("$.deadLetters").value(0))
                .andExpect(jsonPath("$.eventsPerSource['api-test']").value(1));

        mvc.perform(get("/api/stats/throughput").param("granularity", "hour")
                        .param("topicId", String.valueOf(topicId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buckets[0].events").value(1));

        // Paused topic rejects ingestion with 409.
        mvc.perform(post("/api/topics/{id}/pause", topicId)).andExpect(status().isOk());
        mvc.perform(post("/api/topics/{id}/events", topicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"orderId\":\"ord-2\",\"amount\":1}}"))
                .andExpect(status().isConflict());
    }

    @Test
    void validationAndNotFoundErrors() throws Exception {
        mvc.perform(post("/api/topics").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"bad name!\",\"retentionDays\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/topics/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTopics").value(greaterThanOrEqualTo(1)));
    }
}
