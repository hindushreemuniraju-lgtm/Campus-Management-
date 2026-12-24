package com.smartcampus.student.domain;

import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.Person;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.common.exception.InvalidStudentDataException;
import com.smartcampus.student.validation.UsnValidationPolicy;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;
import java.util.UUID;

/**
 * Student academic domain model.
 * Uses an immutable internal {@link UUID} and a validated {@link StudentUsn}.
 */
public class Student extends Person {

    private final StudentUsn usn;
    private final LocalDate dateOfBirth;
    private StudentStatus status;

    public Student(
            UUID id,
            StudentUsn usn,
            String firstName,
            String lastName,
            LocalDate dateOfBirth,
            EmailAddress email,
            String mobileNumber,
            StudentStatus status,
            UsnValidationPolicy usnPolicy,
            Clock clock
    ) {
        super(id, firstName, lastName, email, mobileNumber);
        Objects.requireNonNull(usn, "USN must not be null");
        Objects.requireNonNull(usnPolicy, "USN validation policy must not be null");
        Objects.requireNonNull(clock, "Clock must not be null");

        if (!usnPolicy.isValid(usn)) {
            throw new InvalidStudentDataException(
                    "USN failed validation policy (" + usnPolicy.policyDescription() + "): " + usn);
        }
        if (dateOfBirth == null) {
            throw new InvalidStudentDataException("Date of birth must not be null");
        }
        LocalDate today = LocalDate.now(clock);
        if (dateOfBirth.isAfter(today)) {
            throw new InvalidStudentDataException("Date of birth cannot be in the future");
        }

        this.usn = usn;
        this.dateOfBirth = dateOfBirth;
        this.status = Objects.requireNonNull(status, "Student status must not be null");
    }

    public StudentUsn getUsn() {
        return usn;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public StudentStatus getStatus() {
        return status;
    }

    public void changeStatus(StudentStatus newStatus) {
        this.status = Objects.requireNonNull(newStatus, "Student status must not be null");
    }

    public int calculateAgeYears(Clock clock) {
        Objects.requireNonNull(clock, "Clock must not be null");
        return Period.between(dateOfBirth, LocalDate.now(clock)).getYears();
    }

    @Override
    public UserRole getRole() {
        return UserRole.STUDENT;
    }

    @Override
    public String toString() {
        // Intentionally omits DOB and mobile number to protect student privacy in logs
        return "Student{id=" + getId() + ", usn=" + usn + ", status=" + status + "}";
    }
}
