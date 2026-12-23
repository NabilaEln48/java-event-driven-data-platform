package com.eln.eventplatform.repository;

import com.eln.eventplatform.model.SchemaVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SchemaVersionRepository extends JpaRepository<SchemaVersion, Long> {
    List<SchemaVersion> findByTopicIdOrderByVersionAsc(Long topicId);
    Optional<SchemaVersion> findFirstByTopicIdOrderByVersionDesc(Long topicId);
    Optional<SchemaVersion> findByTopicIdAndVersion(Long topicId, int version);
    void deleteByTopicId(Long topicId);
}
