package com.eln.eventplatform.model;

import jakarta.persistence.*;

import java.time.Instant;

/** An accepted event. The payload is stored as JSON text. */
@Entity
@Table(name = "events",
        uniqueConstraints = @UniqueConstraint(columnNames = {"topic_id", "sequence_number"}))
public class EventRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id")
    private Topic topic;
    @Column(name = "sequence_number", nullable = false)
    private long sequenceNumber;
    private String eventKey;
    private String source;
    @Column(nullable = false, length = 20000)
    private String payload;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventStatus status = EventStatus.RECEIVED;
    /** Schema version the payload was validated against, null if none existed. */
    private Integer schemaVersion;
    @Column(nullable = false)
    private Instant receivedAt = Instant.now();

    protected EventRecord() {}
    public EventRecord(Topic topic, long sequenceNumber, String eventKey, String source,
                       String payload, Integer schemaVersion) {
        this.topic = topic; this.sequenceNumber = sequenceNumber; this.eventKey = eventKey;
        this.source = source; this.payload = payload; this.schemaVersion = schemaVersion;
    }
    public Long getId() { return id; }
    public Topic getTopic() { return topic; }
    public long getSequenceNumber() { return sequenceNumber; }
    public String getEventKey() { return eventKey; }
    public String getSource() { return source; }
    public String getPayload() { return payload; }
    public EventStatus getStatus() { return status; }
    public Integer getSchemaVersion() { return schemaVersion; }
    public Instant getReceivedAt() { return receivedAt; }
    public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }
}
