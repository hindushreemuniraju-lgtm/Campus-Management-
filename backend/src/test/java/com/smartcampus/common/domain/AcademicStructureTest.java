package com.smartcampus.common.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import com.smartcampus.common.exception.InvalidFacultyAssignmentException;
import com.smartcampus.common.exception.InvalidSubjectException;
import com.smartcampus.department.domain.Department;
import com.smartcampus.subject.domain.Subject;
import com.smartcampus.teacher.domain.FacultyAssignment;
import com.smartcampus.teacher.domain.Teacher;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AcademicStructureTest {

    @Test
    void validatesAcademicPeriodAndSemesterBounds() {
        AcademicPeriod yearPeriod = new AcademicPeriod(
                LocalDate.of(2026, 8, 1),
                LocalDate.of(2027, 5, 31)
        );
        AcademicYear year = new AcademicYear(UUID.randomUUID(), "2026-27", yearPeriod, true);
        Semester sem3 = new Semester(UUID.randomUUID(), year.getId(), 3, yearPeriod, 8);

        assertThat(year.isCurrent()).isTrue();
        assertThat(sem3.getSemesterNumber()).isEqualTo(3);

        assertThatThrownBy(() -> new AcademicPeriod(
                LocalDate.of(2026, 8, 1),
                LocalDate.of(2026, 8, 1)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new Semester(UUID.randomUUID(), year.getId(), 9, yearPeriod, 8))
                .isInstanceOf(InvalidAcademicEnrollmentException.class);
    }

    @Test
    void validatesDepartmentSubjectAndTeacherAssignments() {
        Department cse = new Department(UUID.randomUUID(), new DepartmentCode("cse"), "Computer Science", true);
        Subject java = new Subject(UUID.randomUUID(), new SubjectCode("cs301"), "Java Programming", 4, SubjectType.THEORY, true);
        Teacher prof = new Teacher(
                UUID.randomUUID(),
                new FacultyId("fac104"),
                "Suresh",
                "Kumar",
                new EmailAddress("prof.kumar@example.edu"),
                "9000000020",
                cse.getCode(),
                "Associate Professor",
                TeacherStatus.ACTIVE
        );

        FacultyAssignment assignment = new FacultyAssignment(
                UUID.randomUUID(),
                prof.getFacultyId(),
                java.getCode(),
                cse.getCode(),
                UUID.randomUUID(),
                UUID.randomUUID()
        );

        assertThat(cse.getCode().value()).isEqualTo("CSE");
        assertThat(java.getCode().value()).isEqualTo("CS301");
        assertThat(prof.getRole()).isEqualTo(UserRole.TEACHER);
        assertThat(assignment.getSubjectCode()).isEqualTo(java.getCode());

        assertThatThrownBy(() -> new Subject(UUID.randomUUID(), new SubjectCode("CS302"), "", 4, SubjectType.THEORY, true))
                .isInstanceOf(InvalidSubjectException.class);

        assertThatThrownBy(() -> new FacultyAssignment(UUID.randomUUID(), null, java.getCode(), cse.getCode(), UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(InvalidFacultyAssignmentException.class);
    }
}
