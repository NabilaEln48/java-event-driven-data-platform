package com.eln.eventplatform.repository;

import com.eln.eventplatform.model.Subscription;
import com.eln.eventplatform.model.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    List<Subscription> findByTopicIdOrderByIdAsc(Long topicId);
    List<Subscription> findByTopicIdAndStatus(Long topicId, SubscriptionStatus status);
    Optional<Subscription> findByTopicIdAndConsumerNameIgnoreCase(Long topicId, String consumerName);
    long countByTopicId(Long topicId);
    long countByStatus(SubscriptionStatus status);
    void deleteByTopicId(Long topicId);
}
