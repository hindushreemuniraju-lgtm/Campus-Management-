package com.smartcampus.common.domain;

import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents an academic semester within an {@link AcademicYear}.
 * Semester numbers are validated against a configurable upper bound (not hardcoded).
 */
public class Semester {

    private final UUID id;
    private final UUID academicYearId;
    private final int semesterNumber;
    private final AcademicPeriod period;

    public Semester(UUID id, UUID academicYearId, int semesterNumber, AcademicPeriod period, int maxSemesters) {
        this.id = Objects.requireNonNull(id, "Semester ID must not be null");
        this.academicYearId = Objects.requireNonNull(academicYearId, "Academic year ID must not be null");
        if (maxSemesters < 1) {
            throw new InvalidAcademicEnrollmentException("Max semesters must be at least 1");
        }
        if (semesterNumber < 1 || semesterNumber > maxSemesters) {
            throw new InvalidAcademicEnrollmentException(
                    "Semester number must be between 1 and " + maxSemesters);
        }
        this.semesterNumber = semesterNumber;
        this.period = Objects.requireNonNull(period, "Semester period must not be null");
    }

    public UUID getId() {
        return id;
    }

    public UUID getAcademicYearId() {
        return academicYearId;
    }

    public int getSemesterNumber() {
        return semesterNumber;
    }

    public AcademicPeriod getPeriod() {
        return period;
    }
}
