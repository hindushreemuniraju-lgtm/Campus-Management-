package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.timetable.domain.ClassType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

/**
 * JPA entity mapped to {@code timetable_entries}.
 * Foundation for Phase 7 attendance linkage via timetable_entry_id + date + assignment.
 */
@Entity
@Table(name = "timetable_entries")
public class TimetableEntryEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "timetable_version_id", nullable = false)
    private TimetableVersionEntity timetableVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, length = 15)
    private DayOfWeek dayOfWeek;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private PeriodConfigurationEntity period;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private SubjectEntity subject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_assignment_id", nullable = false)
    private FacultyAssignmentEntity facultyAssignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classroom_id", nullable = false)
    private ClassroomEntity classroom;

    @Enumerated(EnumType.STRING)
    @Column(name = "class_type", nullable = false, length = 20)
    private ClassType classType;

    @Column(name = "notes", length = 255)
    private String notes;

    protected TimetableEntryEntity() {
    }

    public TimetableEntryEntity(
            UUID id,
            TimetableVersionEntity timetableVersion,
            DayOfWeek dayOfWeek,
            PeriodConfigurationEntity period,
            LocalTime startTime,
            LocalTime endTime,
            SubjectEntity subject,
            FacultyAssignmentEntity facultyAssignment,
            ClassroomEntity classroom,
            ClassType classType,
            String notes
    ) {
        this.id = id;
        this.timetableVersion = timetableVersion;
        this.dayOfWeek = dayOfWeek;
        this.period = period;
        this.startTime = startTime;
        this.endTime = endTime;
        this.subject = subject;
        this.facultyAssignment = facultyAssignment;
        this.classroom = classroom;
        this.classType = classType;
        this.notes = notes;
    }

    public UUID getId() { return id; }
    public TimetableVersionEntity getTimetableVersion() { return timetableVersion; }
    public DayOfWeek getDayOfWeek() { return dayOfWeek; }
    public PeriodConfigurationEntity getPeriod() { return period; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public SubjectEntity getSubject() { return subject; }
    public FacultyAssignmentEntity getFacultyAssignment() { return facultyAssignment; }
    public ClassroomEntity getClassroom() { return classroom; }
    public ClassType getClassType() { return classType; }
    public String getNotes() { return notes; }

    public void updateSlot(
            DayOfWeek dayOfWeek,
            PeriodConfigurationEntity period,
            SubjectEntity subject,
            FacultyAssignmentEntity facultyAssignment,
            ClassroomEntity classroom,
            ClassType classType,
            String notes
    ) {
        this.dayOfWeek = dayOfWeek;
        this.period = period;
        this.startTime = period.getStartTime();
        this.endTime = period.getEndTime();
        this.subject = subject;
        this.facultyAssignment = facultyAssignment;
        this.classroom = classroom;
        this.classType = classType;
        this.notes = notes;
    }
}
