package com.smartcampus.teacher.persistence.entity;

import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.persistence.converter.EmailAddressConverter;
import com.smartcampus.common.persistence.converter.FacultyIdConverter;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * JPA entity mapped to {@code teachers}.
 */
@Entity
@Table(name = "teachers")
public class TeacherEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Convert(converter = FacultyIdConverter.class)
    @Column(name = "faculty_id", nullable = false, unique = true, length = 20)
    private FacultyId facultyId;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Convert(converter = EmailAddressConverter.class)
    @Column(name = "email", nullable = false, unique = true, length = 160)
    private EmailAddress email;

    @Column(name = "mobile_number", nullable = false, length = 20)
    private String mobileNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private DepartmentEntity department;

    @Column(name = "designation", nullable = false, length = 100)
    private String designation;

    @Enumerated(EnumType.STRING)
    @Column(name = "teacher_status", nullable = false, length = 20)
    private TeacherStatus teacherStatus;

    protected TeacherEntity() {
    }

    public TeacherEntity(
            UUID id,
            FacultyId facultyId,
            String firstName,
            String lastName,
            EmailAddress email,
            String mobileNumber,
            DepartmentEntity department,
            String designation,
            TeacherStatus teacherStatus
    ) {
        this.id = id;
        this.facultyId = facultyId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.mobileNumber = mobileNumber;
        this.department = department;
        this.designation = designation;
        this.teacherStatus = teacherStatus;
    }

    public UUID getId() {
        return id;
    }

    public FacultyId getFacultyId() {
        return facultyId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public EmailAddress getEmail() {
        return email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public DepartmentEntity getDepartment() {
        return department;
    }

    public String getDesignation() {
        return designation;
    }

    public TeacherStatus getTeacherStatus() {
        return teacherStatus;
    }

    public void setTeacherStatus(TeacherStatus teacherStatus) {
        this.teacherStatus = teacherStatus;
    }

    public void updateProfile(String firstName, String lastName, EmailAddress email, String mobileNumber, String designation) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.mobileNumber = mobileNumber;
        this.designation = designation;
    }
}
