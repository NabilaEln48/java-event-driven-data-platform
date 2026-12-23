package com.eln.eventplatform.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "topics", uniqueConstraints = @UniqueConstraint(columnNames = {"name"}))
public class Topic {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String name;
    @Column(length = 1000)
    private String description;
    @Column(nullable = false)
    private int retentionDays;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TopicStatus status = TopicStatus.ACTIVE;
    /** Next per-topic event sequence number to hand out (starts at 1). */
    @Column(nullable = false)
    private long nextSequence = 1;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Topic() {}
    public Topic(String name, String description, int retentionDays) {
        this.name = name; this.description = description; this.retentionDays = retentionDays;
    }
    /** Allocates and returns the next sequence number for this topic. */
    public long allocateSequence() { return nextSequence++; }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getRetentionDays() { return retentionDays; }
    public void setRetentionDays(int retentionDays) { this.retentionDays = retentionDays; }
    public TopicStatus getStatus() { return status; }
    public void setStatus(TopicStatus status) { this.status = status; }
    public long getNextSequence() { return nextSequence; }
    public Instant getCreatedAt() { return createdAt; }
}
