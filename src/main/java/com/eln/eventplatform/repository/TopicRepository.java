package com.eln.eventplatform.repository;

import com.eln.eventplatform.model.Topic;
import com.eln.eventplatform.model.TopicStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TopicRepository extends JpaRepository<Topic, Long> {
    Optional<Topic> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCase(String name);
    long countByStatus(TopicStatus status);

    @Query("""
        SELECT t FROM Topic t WHERE
          (:search IS NULL OR LOWER(t.name) LIKE LOWER(CONCAT('%', :search, '%'))) AND
          (:status IS NULL OR t.status = :status)
        """)
    Page<Topic> search(@Param("search") String search, @Param("status") TopicStatus status,
                       Pageable pageable);
}
