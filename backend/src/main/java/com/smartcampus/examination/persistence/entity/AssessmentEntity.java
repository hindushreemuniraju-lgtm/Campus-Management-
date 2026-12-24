package com.smartcampus.examination.persistence.entity;

import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "assessments")
public class AssessmentEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_assignment_id", nullable = false)
    private FacultyAssignmentEntity facultyAssignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private TeacherEntity teacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private SubjectEntity subject;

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id")
    private AssessmentPolicyEntity policy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "component_id")
    private AssessmentComponentEntity component;

    @Column(name = "assessment_title", nullable = false, length = 150)
    private String assessmentTitle;

    @Column(name = "assessment_date", nullable = false)
    private LocalDate assessmentDate;

    @Column(name = "max_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_status", nullable = false, length = 20)
    private AssessmentStatus assessmentStatus;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "published_by", length = 64)
    private String publishedBy;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected AssessmentEntity() {
    }

    public AssessmentEntity(
            UUID id,
            FacultyAssignmentEntity facultyAssignment,
            TeacherEntity teacher,
            SubjectEntity subject,
            AcademicYearEntity academicYear,
            DepartmentEntity department,
            SemesterEntity semester,
            SectionEntity section,
            AssessmentPolicyEntity policy,
            AssessmentComponentEntity component,
            String assessmentTitle,
            LocalDate assessmentDate,
            BigDecimal maxMarks,
            String description,
            String createdBy
    ) {
        this.id = id;
        this.facultyAssignment = facultyAssignment;
        this.teacher = teacher;
        this.subject = subject;
        this.academicYear = academicYear;
        this.department = department;
        this.semester = semester;
        this.section = section;
        this.policy = policy;
        this.component = component;
        this.assessmentTitle = assessmentTitle;
        this.assessmentDate = assessmentDate;
        this.maxMarks = maxMarks;
        this.description = description;
        this.assessmentStatus = AssessmentStatus.DRAFT;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public FacultyAssignmentEntity getFacultyAssignment() { return facultyAssignment; }
    public TeacherEntity getTeacher() { return teacher; }
    public SubjectEntity getSubject() { return subject; }
    public AcademicYearEntity getAcademicYear() { return academicYear; }
    public DepartmentEntity getDepartment() { return department; }
    public SemesterEntity getSemester() { return semester; }
    public SectionEntity getSection() { return section; }
    public AssessmentPolicyEntity getPolicy() { return policy; }
    public AssessmentComponentEntity getComponent() { return component; }
    public String getAssessmentTitle() { return assessmentTitle; }
    public LocalDate getAssessmentDate() { return assessmentDate; }
    public BigDecimal getMaxMarks() { return maxMarks; }
    public String getDescription() { return description; }
    public AssessmentStatus getAssessmentStatus() { return assessmentStatus; }
    public String getCreatedBy() { return createdBy; }
    public String getPublishedBy() { return publishedBy; }
    public Instant getPublishedAt() { return publishedAt; }

    public void publish(String actor, Instant now) {
        if (this.assessmentStatus != AssessmentStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT assessments can be published");
        }
        this.assessmentStatus = AssessmentStatus.PUBLISHED;
        this.publishedBy = actor;
        this.publishedAt = now;
    }

    public void archive() {
        this.assessmentStatus = AssessmentStatus.ARCHIVED;
    }
}
