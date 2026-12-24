package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.domain.AnnouncementStatus;
import com.smartcampus.notification.persistence.entity.CampusAnnouncementEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CampusAnnouncementJpaRepository extends JpaRepository<CampusAnnouncementEntity, UUID> {

    @EntityGraph(attributePaths = {"department", "semester", "section"})
    Page<CampusAnnouncementEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("""
            SELECT a FROM CampusAnnouncementEntity a
            WHERE a.announcementStatus = com.smartcampus.notification.domain.AnnouncementStatus.SCHEDULED
              AND a.scheduledPublishAt <= :now
            """)
    List<CampusAnnouncementEntity> findDueScheduledAnnouncements(@Param("now") Instant now);
}
