package com.eln.eventplatform.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * One version of a topic's schema. Field definitions are stored as a JSON
 * array text, e.g. [{"name":"orderId","type":"STRING","required":true}].
 */
@Entity
@Table(name = "schema_versions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"topic_id", "version"}))
public class SchemaVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id")
    private Topic topic;
    @Column(nullable = false)
    private int version;
    @Column(nullable = false, length = 10000)
    private String fieldsJson;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected SchemaVersion() {}
    public SchemaVersion(Topic topic, int version, String fieldsJson) {
        this.topic = topic; this.version = version; this.fieldsJson = fieldsJson;
    }
    public Long getId() { return id; }
    public Topic getTopic() { return topic; }
    public int getVersion() { return version; }
    public String getFieldsJson() { return fieldsJson; }
    public Instant getCreatedAt() { return createdAt; }
}
