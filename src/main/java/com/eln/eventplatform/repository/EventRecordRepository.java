package com.eln.eventplatform.repository;

import com.eln.eventplatform.model.EventRecord;
import com.eln.eventplatform.model.EventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EventRecordRepository extends JpaRepository<EventRecord, Long> {
    long countByTopicId(Long topicId);
    List<EventRecord> findByTopicId(Long topicId);

    @Query("""
        SELECT e FROM EventRecord e WHERE e.topic.id = :topicId AND
          (:status IS NULL OR e.status = :status) AND
          (:source IS NULL OR e.source = :source) AND
          (:eventKey IS NULL OR e.eventKey = :eventKey)
        """)
    Page<EventRecord> search(@Param("topicId") Long topicId, @Param("status") EventStatus status,
                             @Param("source") String source, @Param("eventKey") String eventKey,
                             Pageable pageable);

    @Query("SELECT e.source, COUNT(e) FROM EventRecord e WHERE e.source IS NOT NULL GROUP BY e.source")
    List<Object[]> countBySource();

    @Query("SELECT e.source, COUNT(e) FROM EventRecord e WHERE e.topic.id = :topicId AND e.source IS NOT NULL GROUP BY e.source")
    List<Object[]> countBySourceForTopic(@Param("topicId") Long topicId);

    void deleteByTopicId(Long topicId);
}
