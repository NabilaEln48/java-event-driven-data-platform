package com.eln.eventplatform.repository;

import com.eln.eventplatform.model.Delivery;
import com.eln.eventplatform.model.DeliveryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {
    List<Delivery> findByEventIdOrderByIdAsc(Long eventId);
    long countByStatus(DeliveryStatus status);
    long countByEventTopicIdAndStatus(Long topicId, DeliveryStatus status);

    @Query("""
        SELECT d FROM Delivery d WHERE
          (:topicId IS NULL OR d.event.topic.id = :topicId) AND
          d.status IN :statuses AND
          (:force = TRUE OR d.nextAttemptAt IS NULL OR d.nextAttemptAt <= :now)
        ORDER BY d.id ASC
        """)
    List<Delivery> findProcessable(@Param("topicId") Long topicId,
                                   @Param("statuses") Collection<DeliveryStatus> statuses,
                                   @Param("now") Instant now, @Param("force") boolean force);

    @Query("""
        SELECT d FROM Delivery d WHERE d.event.topic.id = :topicId AND
          (:status IS NULL OR d.status = :status)
        """)
    Page<Delivery> searchByTopic(@Param("topicId") Long topicId,
                                 @Param("status") DeliveryStatus status, Pageable pageable);

    List<Delivery> findByEventTopicIdAndStatusOrderByIdAsc(Long topicId, DeliveryStatus status);

    @Query("DELETE FROM Delivery d WHERE d.event.topic.id = :topicId")
    @org.springframework.data.jpa.repository.Modifying
    void deleteByTopicId(@Param("topicId") Long topicId);
}
