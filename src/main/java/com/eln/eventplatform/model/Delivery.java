package com.eln.eventplatform.model;

import jakarta.persistence.*;

import java.time.Instant;

/** One subscription's delivery of one event, with retry bookkeeping. */
@Entity
@Table(name = "deliveries",
        uniqueConstraints = @UniqueConstraint(columnNames = {"event_id", "subscription_id"}))
public class Delivery {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id")
    private EventRecord event;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id")
    private Subscription subscription;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryStatus status = DeliveryStatus.PENDING;
    @Column(nullable = false)
    private int attemptCount;
    private Instant nextAttemptAt;
    private Instant lastAttemptAt;
    private Instant deliveredAt;
    @Column(length = 1000)
    private String lastError;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Delivery() {}
    public Delivery(EventRecord event, Subscription subscription) {
        this.event = event; this.subscription = subscription;
        this.nextAttemptAt = Instant.now();
    }
    public Long getId() { return id; }
    public EventRecord getEvent() { return event; }
    public Subscription getSubscription() { return subscription; }
    public DeliveryStatus getStatus() { return status; }
    public void setStatus(DeliveryStatus status) { this.status = status; }
    public int getAttemptCount() { return attemptCount; }
    public void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public void setNextAttemptAt(Instant nextAttemptAt) { this.nextAttemptAt = nextAttemptAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public void setLastAttemptAt(Instant lastAttemptAt) { this.lastAttemptAt = lastAttemptAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public Instant getCreatedAt() { return createdAt; }
}
