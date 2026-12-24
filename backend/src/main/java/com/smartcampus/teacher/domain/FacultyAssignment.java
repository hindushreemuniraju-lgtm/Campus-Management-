package com.smartcampus.teacher.domain;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.exception.InvalidFacultyAssignmentException;
import java.util.Objects;
import java.util.UUID;

/**
 * Assigns a lecturer ({@link FacultyId}) to a {@link SubjectCode} and {@link Section}.
 */
public class FacultyAssignment {

    private final UUID id;
    private final FacultyId facultyId;
    private final SubjectCode subjectCode;
    private final DepartmentCode departmentCode;
    private final UUID sectionId;
    private final UUID academicYearId;

    public FacultyAssignment(
            UUID id,
            FacultyId facultyId,
            SubjectCode subjectCode,
            DepartmentCode departmentCode,
            UUID sectionId,
            UUID academicYearId
    ) {
        if (id == null || facultyId == null || subjectCode == null
                || departmentCode == null || sectionId == null || academicYearId == null) {
            throw new InvalidFacultyAssignmentException("All faculty assignment references are required");
        }
        this.id = id;
        this.facultyId = facultyId;
        this.subjectCode = subjectCode;
        this.departmentCode = departmentCode;
        this.sectionId = sectionId;
        this.academicYearId = academicYearId;
    }

    public UUID getId() {
        return id;
    }

    public FacultyId getFacultyId() {
        return facultyId;
    }

    public SubjectCode getSubjectCode() {
        return subjectCode;
    }

    public DepartmentCode getDepartmentCode() {
        return departmentCode;
    }

    public UUID getSectionId() {
        return sectionId;
    }

    public UUID getAcademicYearId() {
        return academicYearId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FacultyAssignment that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
