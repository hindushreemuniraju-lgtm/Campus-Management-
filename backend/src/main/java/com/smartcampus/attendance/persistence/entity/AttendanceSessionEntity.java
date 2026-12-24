package com.smartcampus.attendance.persistence.entity;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * JPA entity mapped to {@code attendance_sessions}.
 * Preserves immutable {@code originalSubmittedAt} for Phase 8 24-hour correction locking.
 */
@Entity
@Table(name = "attendance_sessions")
public class AttendanceSessionEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "timetable_entry_id", nullable = false)
    private TimetableEntryEntity timetableEntry;

    @Column(name = "class_date", nullable = false)
    private LocalDate classDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYearEntity academicYear;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private SemesterEntity semester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private SectionEntity section;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private SubjectEntity subject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_assignment_id", nullable = false)
    private FacultyAssignmentEntity facultyAssignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private TeacherEntity teacher;

    @Column(name = "scheduled_start_time", nullable = false)
    private LocalTime scheduledStartTime;

    @Column(name = "scheduled_end_time", nullable = false)
    private LocalTime scheduledEndTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_status", nullable = false, length = 20)
    private AttendanceSessionStatus sessionStatus;

    @Column(name = "original_submitted_at")
    private Instant originalSubmittedAt;

    @Column(name = "submitted_by", length = 64)
    private String submittedBy;

    protected AttendanceSessionEntity() {
    }

    public AttendanceSessionEntity(
            UUID id,
            TimetableEntryEntity timetableEntry,
            LocalDate classDate,
            AcademicYearEntity academicYear,
            DepartmentEntity department,
            SemesterEntity semester,
            SectionEntity section,
            SubjectEntity subject,
            FacultyAssignmentEntity facultyAssignment,
            TeacherEntity teacher,
            LocalTime scheduledStartTime,
            LocalTime scheduledEndTime
    ) {
        this.id = id;
        this.timetableEntry = timetableEntry;
        this.classDate = classDate;
        this.academicYear = academicYear;
        this.department = department;
        this.semester = semester;
        this.section = section;
        this.subject = subject;
        this.facultyAssignment = facultyAssignment;
        this.teacher = teacher;
        this.scheduledStartTime = scheduledStartTime;
        this.scheduledEndTime = scheduledEndTime;
        this.sessionStatus = AttendanceSessionStatus.DRAFT;
    }

    public UUID getId() { return id; }
    public TimetableEntryEntity getTimetableEntry() { return timetableEntry; }
    public LocalDate getClassDate() { return classDate; }
    public AcademicYearEntity getAcademicYear() { return academicYear; }
    public DepartmentEntity getDepartment() { return department; }
    public SemesterEntity getSemester() { return semester; }
    public SectionEntity getSection() { return section; }
    public SubjectEntity getSubject() { return subject; }
    public FacultyAssignmentEntity getFacultyAssignment() { return facultyAssignment; }
    public TeacherEntity getTeacher() { return teacher; }
    public LocalTime getScheduledStartTime() { return scheduledStartTime; }
    public LocalTime getScheduledEndTime() { return scheduledEndTime; }
    public AttendanceSessionStatus getSessionStatus() { return sessionStatus; }
    public Instant getOriginalSubmittedAt() { return originalSubmittedAt; }
    public String getSubmittedBy() { return submittedBy; }

    public void markSubmitted(String lecturerIdentifier, Instant submittedAtUtc) {
        if (this.sessionStatus == AttendanceSessionStatus.SUBMITTED) {
            throw new IllegalStateException("Attendance session is already submitted");
        }
        this.sessionStatus = AttendanceSessionStatus.SUBMITTED;
        this.originalSubmittedAt = submittedAtUtc;
        this.submittedBy = lecturerIdentifier;
    }
}
