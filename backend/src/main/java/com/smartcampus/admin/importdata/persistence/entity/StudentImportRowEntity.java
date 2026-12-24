package com.smartcampus.admin.importdata.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "student_import_rows")
public class StudentImportRowEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private StudentImportBatchEntity batch;

    @Column(name = "row_number", nullable = false)
    private int rowNumber;

    @Column(name = "usn", length = 30)
    private String usn;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "department_code", length = 20)
    private String departmentCode;

    @Column(name = "academic_year_label", length = 30)
    private String academicYearLabel;

    @Column(name = "semester_number")
    private Integer semesterNumber;

    @Column(name = "section_name", length = 20)
    private String sectionName;

    @Column(name = "student_email", length = 160)
    private String studentEmail;

    @Column(name = "student_mobile", length = 30)
    private String studentMobile;

    @Column(name = "parent_name", length = 160)
    private String parentName;

    @Column(name = "parent_mobile", length = 30)
    private String parentMobile;

    @Column(name = "parent_relationship", length = 30)
    private String parentRelationship;

    @Column(name = "parent_consent", nullable = false)
    private boolean parentConsent;

    @Column(name = "valid", nullable = false)
    private boolean valid;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    protected StudentImportRowEntity() {
    }

    public StudentImportRowEntity(
            UUID id,
            StudentImportBatchEntity batch,
            int rowNumber,
            String usn,
            String firstName,
            String lastName,
            LocalDate dateOfBirth,
            String departmentCode,
            String academicYearLabel,
            Integer semesterNumber,
            String sectionName,
            String studentEmail,
            String studentMobile,
            String parentName,
            String parentMobile,
            String parentRelationship,
            boolean parentConsent,
            boolean valid,
            String errorMessage
    ) {
        this.id = id;
        this.batch = batch;
        this.rowNumber = rowNumber;
        this.usn = usn;
        this.firstName = firstName;
        this.lastName = lastName;
        this.dateOfBirth = dateOfBirth;
        this.departmentCode = departmentCode;
        this.academicYearLabel = academicYearLabel;
        this.semesterNumber = semesterNumber;
        this.sectionName = sectionName;
        this.studentEmail = studentEmail;
        this.studentMobile = studentMobile;
        this.parentName = parentName;
        this.parentMobile = parentMobile;
        this.parentRelationship = parentRelationship;
        this.parentConsent = parentConsent;
        this.valid = valid;
        this.errorMessage = errorMessage;
    }

    public UUID getId() { return id; }
    public int getRowNumber() { return rowNumber; }
    public String getUsn() { return usn; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getDepartmentCode() { return departmentCode; }
    public String getAcademicYearLabel() { return academicYearLabel; }
    public Integer getSemesterNumber() { return semesterNumber; }
    public String getSectionName() { return sectionName; }
    public String getStudentEmail() { return studentEmail; }
    public String getStudentMobile() { return studentMobile; }
    public String getParentName() { return parentName; }
    public String getParentMobile() { return parentMobile; }
    public String getParentRelationship() { return parentRelationship; }
    public boolean isParentConsent() { return parentConsent; }
    public boolean isValid() { return valid; }
    public String getErrorMessage() { return errorMessage; }
}
