package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.DeliveryDtos.DeliveryResponse;
import com.eln.eventplatform.dto.DeliveryDtos.ProcessResult;
import com.eln.eventplatform.dto.DeliveryDtos.ReplayResult;
import com.eln.eventplatform.exception.ConflictException;
import com.eln.eventplatform.exception.NotFoundException;
import com.eln.eventplatform.model.Delivery;
import com.eln.eventplatform.model.DeliveryStatus;
import com.eln.eventplatform.model.Subscription;
import com.eln.eventplatform.repository.DeliveryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Delivery processing with exponential backoff and a dead letter queue.
 * The consumer is simulated (see {@link Subscription}): an attempt fails
 * when simulateFailure is on, or while attemptCount &lt;= failFirstAttempts.
 * Total attempts allowed = 1 + maxRetries; exhausting them moves the
 * delivery to DEAD_LETTER. Backoff after failed attempt n is
 * min(3600, 10 * 2^(n-1)) seconds — computed, never slept.
 */
@Service
public class DeliveryService {
    static final long BASE_BACKOFF_SECONDS = 10;
    static final long MAX_BACKOFF_SECONDS = 3600;

    private final DeliveryRepository deliveries;
    private final TopicService topicService;

    public DeliveryService(DeliveryRepository deliveries, TopicService topicService) {
        this.deliveries = deliveries; this.topicService = topicService;
    }

    public static long backoffSeconds(int failedAttempt) {
        long delay = BASE_BACKOFF_SECONDS << Math.min(failedAttempt - 1, 20);
        return Math.min(MAX_BACKOFF_SECONDS, delay);
    }

    /** Attempts every due PENDING/FAILED delivery (all topics when topicId is null). */
    @Transactional
    public ProcessResult process(Long topicId, boolean force) {
        if (topicId != null) topicService.require(topicId);
        Instant now = Instant.now();
        List<Delivery> due = deliveries.findProcessable(topicId,
                List.of(DeliveryStatus.PENDING, DeliveryStatus.FAILED), now, force);
        int delivered = 0, failed = 0, deadLettered = 0;
        for (Delivery delivery : due) {
            DeliveryStatus outcome = attempt(delivery, now);
            switch (outcome) {
                case DELIVERED -> delivered++;
                case FAILED -> failed++;
                case DEAD_LETTER -> deadLettered++;
                default -> { }
            }
        }
        return new ProcessResult(due.size(), delivered, failed, deadLettered);
    }

    private DeliveryStatus attempt(Delivery delivery, Instant now) {
        Subscription subscription = delivery.getSubscription();
        int attempt = delivery.getAttemptCount() + 1;
        delivery.setAttemptCount(attempt);
        delivery.setLastAttemptAt(now);
        boolean fails = subscription.isSimulateFailure()
                || attempt <= subscription.getFailFirstAttempts();
        if (!fails) {
            delivery.setStatus(DeliveryStatus.DELIVERED);
            delivery.setDeliveredAt(now);
            delivery.setNextAttemptAt(null);
            delivery.setLastError(null);
            return DeliveryStatus.DELIVERED;
        }
        delivery.setLastError("Simulated consumer '" + subscription.getConsumerName()
                + "' rejected delivery (attempt " + attempt + ")");
        if (attempt > subscription.getMaxRetries()) {
            delivery.setStatus(DeliveryStatus.DEAD_LETTER);
            delivery.setNextAttemptAt(null);
            return DeliveryStatus.DEAD_LETTER;
        }
        delivery.setStatus(DeliveryStatus.FAILED);
        delivery.setNextAttemptAt(now.plusSeconds(backoffSeconds(attempt)));
        return DeliveryStatus.FAILED;
    }

    @Transactional(readOnly = true)
    public Page<DeliveryResponse> listForTopic(Long topicId, DeliveryStatus status,
                                               Pageable pageable) {
        topicService.require(topicId);
        return deliveries.searchByTopic(topicId, status, pageable).map(DeliveryResponse::from);
    }

    @Transactional(readOnly = true)
    public DeliveryResponse get(Long id) {
        return DeliveryResponse.from(require(id));
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> deadLetters(Long topicId) {
        topicService.require(topicId);
        return deliveries.findByEventTopicIdAndStatusOrderByIdAsc(topicId, DeliveryStatus.DEAD_LETTER)
                .stream().map(DeliveryResponse::from).toList();
    }

    /** Resets a dead-letter delivery to PENDING with zero attempts. */
    @Transactional
    public DeliveryResponse replay(Long deliveryId) {
        Delivery delivery = require(deliveryId);
        if (delivery.getStatus() != DeliveryStatus.DEAD_LETTER) {
            throw new ConflictException("Only DEAD_LETTER deliveries can be replayed; delivery "
                    + deliveryId + " is " + delivery.getStatus());
        }
        reset(delivery);
        return DeliveryResponse.from(delivery);
    }

    @Transactional
    public ReplayResult replayAll(Long topicId) {
        topicService.require(topicId);
        List<Delivery> dead = deliveries.findByEventTopicIdAndStatusOrderByIdAsc(
                topicId, DeliveryStatus.DEAD_LETTER);
        dead.forEach(this::reset);
        return new ReplayResult(dead.size());
    }

    private void reset(Delivery delivery) {
        delivery.setStatus(DeliveryStatus.PENDING);
        delivery.setAttemptCount(0);
        delivery.setNextAttemptAt(Instant.now());
        delivery.setLastError(null);
        delivery.setDeliveredAt(null);
    }

    public Delivery require(Long id) {
        return deliveries.findById(id)
                .orElseThrow(() -> new NotFoundException("Delivery not found: " + id));
    }
}
