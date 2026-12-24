package com.smartcampus.notification.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.notification.domain.AnnouncementScope;
import com.smartcampus.notification.domain.AnnouncementStatus;
import com.smartcampus.notification.domain.NotificationPriority;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "campus_announcements")
public class CampusAnnouncementEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private NotificationPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_scope", nullable = false, length = 30)
    private AnnouncementScope targetScope;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id")
    private SemesterEntity semester;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id")
    private SectionEntity section;

    @Enumerated(EnumType.STRING)
    @Column(name = "announcement_status", nullable = false, length = 20)
    private AnnouncementStatus announcementStatus;

    @Column(name = "scheduled_publish_at")
    private Instant scheduledPublishAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "recipient_count", nullable = false)
    private int recipientCount;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "published_by", length = 64)
    private String publishedBy;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected CampusAnnouncementEntity() {
    }

    public CampusAnnouncementEntity(
            UUID id,
            String title,
            String message,
            NotificationPriority priority,
            AnnouncementScope targetScope,
            DepartmentEntity department,
            SemesterEntity semester,
            SectionEntity section,
            Instant scheduledPublishAt,
            Instant expiresAt,
            String createdBy
    ) {
        this.id = id;
        this.title = title;
        this.message = message;
        this.priority = priority;
        this.targetScope = targetScope;
        this.department = department;
        this.semester = semester;
        this.section = section;
        this.announcementStatus = scheduledPublishAt != null ? AnnouncementStatus.SCHEDULED : AnnouncementStatus.DRAFT;
        this.scheduledPublishAt = scheduledPublishAt;
        this.expiresAt = expiresAt;
        this.recipientCount = 0;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public NotificationPriority getPriority() { return priority; }
    public AnnouncementScope getTargetScope() { return targetScope; }
    public DepartmentEntity getDepartment() { return department; }
    public SemesterEntity getSemester() { return semester; }
    public SectionEntity getSection() { return section; }
    public AnnouncementStatus getAnnouncementStatus() { return announcementStatus; }
    public Instant getScheduledPublishAt() { return scheduledPublishAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public int getRecipientCount() { return recipientCount; }
    public String getCreatedBy() { return createdBy; }
    public String getPublishedBy() { return publishedBy; }
    public Instant getPublishedAt() { return publishedAt; }

    public void updateDraft(
            String title,
            String message,
            NotificationPriority priority,
            Instant scheduledPublishAt,
            Instant expiresAt
    ) {
        if (this.announcementStatus == AnnouncementStatus.PUBLISHED) {
            throw new IllegalStateException("Published announcements cannot be edited");
        }
        this.title = title;
        this.message = message;
        this.priority = priority;
        this.scheduledPublishAt = scheduledPublishAt;
        this.expiresAt = expiresAt;
        this.announcementStatus = scheduledPublishAt != null ? AnnouncementStatus.SCHEDULED : AnnouncementStatus.DRAFT;
    }

    public void publish(String actor, int recipientCount, Instant now) {
        this.announcementStatus = AnnouncementStatus.PUBLISHED;
        this.publishedBy = actor;
        this.recipientCount = recipientCount;
        this.publishedAt = now;
    }
}
