package com.smartcampus.student.persistence.entity;

import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.persistence.converter.EmailAddressConverter;
import com.smartcampus.common.persistence.converter.StudentUsnConverter;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA entity mapped to {@code students}.
 * Passwords and authentication credentials are intentionally excluded.
 */
@Entity
@Table(name = "students")
public class StudentEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Convert(converter = StudentUsnConverter.class)
    @Column(name = "usn", nullable = false, unique = true, length = 20)
    private StudentUsn usn;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Convert(converter = EmailAddressConverter.class)
    @Column(name = "email", nullable = false, unique = true, length = 160)
    private EmailAddress email;

    @Column(name = "mobile_number", nullable = false, length = 20)
    private String mobileNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "student_status", nullable = false, length = 20)
    private StudentStatus studentStatus;

    protected StudentEntity() {
    }

    public StudentEntity(
            UUID id,
            StudentUsn usn,
            String firstName,
            String lastName,
            LocalDate dateOfBirth,
            EmailAddress email,
            String mobileNumber,
            StudentStatus studentStatus
    ) {
        this.id = id;
        this.usn = usn;
        this.firstName = firstName;
        this.lastName = lastName;
        this.dateOfBirth = dateOfBirth;
        this.email = email;
        this.mobileNumber = mobileNumber;
        this.studentStatus = studentStatus;
    }

    public UUID getId() {
        return id;
    }

    public StudentUsn getUsn() {
        return usn;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public EmailAddress getEmail() {
        return email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public StudentStatus getStudentStatus() {
        return studentStatus;
    }

    public void setStudentStatus(StudentStatus studentStatus) {
        this.studentStatus = studentStatus;
    }

    public void updateProfile(String firstName, String lastName, EmailAddress email, String mobileNumber) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.mobileNumber = mobileNumber;
    }

    @Override
    public String toString() {
        return "StudentEntity{id=" + id + ", usn=" + usn + ", status=" + studentStatus + "}";
    }
}
