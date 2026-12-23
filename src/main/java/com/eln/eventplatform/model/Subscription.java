package com.eln.eventplatform.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * A consumer subscribed to a topic. There is no real external consumer in
 * this platform, so delivery outcome is simulated deterministically:
 * {@code simulateFailure} makes every attempt fail, and
 * {@code failFirstAttempts} makes only that many initial attempts fail
 * (a flaky consumer that then recovers). Both default to success.
 */
@Entity
@Table(name = "subscriptions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"topic_id", "consumer_name"}))
public class Subscription {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id")
    private Topic topic;
    @Column(name = "consumer_name", nullable = false)
    private String consumerName;
    /** Retries allowed after the first attempt; total attempts = 1 + maxRetries. */
    @Column(nullable = false)
    private int maxRetries;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubscriptionStatus status = SubscriptionStatus.ACTIVE;
    @Column(nullable = false)
    private boolean simulateFailure;
    @Column(nullable = false)
    private int failFirstAttempts;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Subscription() {}
    public Subscription(Topic topic, String consumerName, int maxRetries,
                        boolean simulateFailure, int failFirstAttempts) {
        this.topic = topic; this.consumerName = consumerName; this.maxRetries = maxRetries;
        this.simulateFailure = simulateFailure; this.failFirstAttempts = failFirstAttempts;
    }
    public Long getId() { return id; }
    public Topic getTopic() { return topic; }
    public String getConsumerName() { return consumerName; }
    public int getMaxRetries() { return maxRetries; }
    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
    public SubscriptionStatus getStatus() { return status; }
    public void setStatus(SubscriptionStatus status) { this.status = status; }
    public boolean isSimulateFailure() { return simulateFailure; }
    public void setSimulateFailure(boolean simulateFailure) { this.simulateFailure = simulateFailure; }
    public int getFailFirstAttempts() { return failFirstAttempts; }
    public void setFailFirstAttempts(int failFirstAttempts) { this.failFirstAttempts = failFirstAttempts; }
    public Instant getCreatedAt() { return createdAt; }
}
