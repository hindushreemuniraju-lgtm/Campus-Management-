package com.smartcampus.student.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.common.exception.InvalidStudentDataException;
import com.smartcampus.student.validation.DefaultUsnValidationPolicy;
import com.smartcampus.student.validation.UsnValidationPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StudentDomainTest {

    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-22T05:00:00Z"), ZoneOffset.UTC);
    private final UsnValidationPolicy policy = new DefaultUsnValidationPolicy();

    @Test
    void createsValidStudentAndMasksEmailInRecordToString() {
        UUID id = UUID.randomUUID();
        Student student = new Student(
                id,
                new StudentUsn(" 1xx26cs001 "),
                "Rahul",
                "Kumar",
                LocalDate.of(2007, 8, 15),
                new EmailAddress("rahul.kumar@example.edu"),
                "+919000000001",
                StudentStatus.ACTIVE,
                policy,
                fixedClock
        );

        assertThat(student.getUsn().value()).isEqualTo("1XX26CS001");
        assertThat(student.getFullName()).isEqualTo("Rahul Kumar");
        assertThat(student.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(student.calculateAgeYears(fixedClock)).isEqualTo(19);
        assertThat(student.getEmail().toString()).isEqualTo("r***@example.edu");
        assertThat(student.toString()).doesNotContain("2007-08-15").doesNotContain("9000000001");
    }

    @Test
    void rejectsEmptyUsn() {
        assertThatThrownBy(() -> new StudentUsn("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsFutureDateOfBirthUsingFixedClock() {
        assertThatThrownBy(() -> new Student(
                UUID.randomUUID(),
                new StudentUsn("1XX26CS002"),
                "Ananya",
                "Sharma",
                LocalDate.of(2027, 1, 1),
                new EmailAddress("ananya@example.edu"),
                "9000000002",
                StudentStatus.ACTIVE,
                policy,
                fixedClock
        )).isInstanceOf(InvalidStudentDataException.class)
                .hasMessageContaining("future");
    }

    @Test
    void rejectsUsnViolatingCustomPolicy() {
        UsnValidationPolicy strictPolicy = new DefaultUsnValidationPolicy("^1XX\\d{2}CS\\d{3}$", "Strict CSE USN");

        assertThatThrownBy(() -> new Student(
                UUID.randomUUID(),
                new StudentUsn("INVALID99"),
                "Vikram",
                "Rao",
                LocalDate.of(2007, 11, 3),
                new EmailAddress("vikram@example.edu"),
                "9000000003",
                StudentStatus.ACTIVE,
                strictPolicy,
                fixedClock
        )).isInstanceOf(InvalidStudentDataException.class);
    }

    @Test
    void personEqualityUsesImmutableId() {
        UUID sharedId = UUID.randomUUID();
        Student a = new Student(sharedId, new StudentUsn("1XX26CS001"), "Rahul", "Kumar",
                LocalDate.of(2007, 8, 15), new EmailAddress("a@example.edu"), "9000000001",
                StudentStatus.ACTIVE, policy, fixedClock);
        Student b = new Student(sharedId, new StudentUsn("1XX26CS001"), "Rahul", "Kumar",
                LocalDate.of(2007, 8, 15), new EmailAddress("a@example.edu"), "9000000001",
                StudentStatus.ACTIVE, policy, fixedClock);

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
    }
}
