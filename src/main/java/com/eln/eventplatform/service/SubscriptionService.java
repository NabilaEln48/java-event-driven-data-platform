package com.eln.eventplatform.service;

import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionRequest;
import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionResponse;
import com.eln.eventplatform.dto.SubscriptionDtos.SubscriptionUpdateRequest;
import com.eln.eventplatform.exception.ConflictException;
import com.eln.eventplatform.exception.NotFoundException;
import com.eln.eventplatform.model.Subscription;
import com.eln.eventplatform.model.Topic;
import com.eln.eventplatform.repository.SubscriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SubscriptionService {
    static final int DEFAULT_MAX_RETRIES = 3;

    private final SubscriptionRepository subscriptions;
    private final TopicService topicService;

    public SubscriptionService(SubscriptionRepository subscriptions, TopicService topicService) {
        this.subscriptions = subscriptions; this.topicService = topicService;
    }

    @Transactional
    public SubscriptionResponse create(Long topicId, SubscriptionRequest request) {
        Topic topic = topicService.require(topicId);
        if (subscriptions.findByTopicIdAndConsumerNameIgnoreCase(topicId, request.consumerName())
                .isPresent()) {
            throw new ConflictException("Consumer '" + request.consumerName()
                    + "' is already subscribed to topic " + topic.getName());
        }
        Subscription subscription = new Subscription(topic, request.consumerName(),
                request.maxRetries() == null ? DEFAULT_MAX_RETRIES : request.maxRetries(),
                Boolean.TRUE.equals(request.simulateFailure()),
                request.failFirstAttempts() == null ? 0 : request.failFirstAttempts());
        return SubscriptionResponse.from(subscriptions.save(subscription));
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> listForTopic(Long topicId) {
        topicService.require(topicId);
        return subscriptions.findByTopicIdOrderByIdAsc(topicId).stream()
                .map(SubscriptionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse get(Long id) {
        return SubscriptionResponse.from(require(id));
    }

    @Transactional
    public SubscriptionResponse update(Long id, SubscriptionUpdateRequest request) {
        Subscription subscription = require(id);
        if (request.maxRetries() != null) subscription.setMaxRetries(request.maxRetries());
        if (request.status() != null) subscription.setStatus(request.status());
        if (request.simulateFailure() != null) {
            subscription.setSimulateFailure(request.simulateFailure());
        }
        if (request.failFirstAttempts() != null) {
            subscription.setFailFirstAttempts(request.failFirstAttempts());
        }
        return SubscriptionResponse.from(subscription);
    }

    @Transactional
    public void delete(Long id) {
        subscriptions.delete(require(id));
    }

    public Subscription require(Long id) {
        return subscriptions.findById(id)
                .orElseThrow(() -> new NotFoundException("Subscription not found: " + id));
    }
}
