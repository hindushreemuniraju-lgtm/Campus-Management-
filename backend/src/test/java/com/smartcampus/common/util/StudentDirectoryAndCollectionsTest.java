package com.smartcampus.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.exception.DuplicateUsnException;
import com.smartcampus.common.repository.CrudMemoryRepository;
import com.smartcampus.common.repository.InMemoryRepository;
import com.smartcampus.student.domain.Student;
import com.smartcampus.student.validation.DefaultUsnValidationPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StudentDirectoryAndCollectionsTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-22T05:00:00Z"), ZoneOffset.UTC);
    private final DefaultUsnValidationPolicy policy = new DefaultUsnValidationPolicy();

    private Student makeStudent(String usn, String first, String last, StudentStatus status) {
        return new Student(
                UUID.randomUUID(),
                new StudentUsn(usn),
                first,
                last,
                LocalDate.of(2007, 5, 10),
                new EmailAddress(first.toLowerCase() + "@example.edu"),
                "9000000099",
                status,
                policy,
                clock
        );
    }

    @Test
    void filtersSortsGroupsAndFindsStudentsByUsn() {
        Student rahul = makeStudent("1XX26CS001", "Rahul", "Kumar", StudentStatus.ACTIVE);
        Student ananya = makeStudent("1XX26CS002", "Ananya", "Sharma", StudentStatus.ACTIVE);
        Student vikram = makeStudent("1XX26EC001", "Vikram", "Rao", StudentStatus.ON_LEAVE);

        List<Student> all = List.of(rahul, ananya, vikram);

        List<Student> activeSorted = StudentDirectoryService.filterActiveSortedByName(all);
        assertThat(activeSorted).containsExactly(ananya, rahul);

        assertThat(StudentDirectoryService.findByUsn(all, new StudentUsn("1XX26CS002")))
                .contains(ananya);
        assertThat(StudentDirectoryService.groupByStatus(all).get(StudentStatus.ON_LEAVE))
                .containsExactly(vikram);
    }

    @Test
    void detectsDuplicateUsnsAndSupportsGenericMemoryRepository() {
        Student s1 = makeStudent("1XX26CS001", "Rahul", "Kumar", StudentStatus.ACTIVE);
        Student s1Dup = makeStudent("1XX26CS001", "Rahul", "Dup", StudentStatus.ACTIVE);

        assertThatThrownBy(() -> StudentDirectoryService.ensureNoDuplicateUsns(List.of(s1, s1Dup)))
                .isInstanceOf(DuplicateUsnException.class);

        InMemoryRepository<Student, StudentUsn> repo = new CrudMemoryRepository<>();
        repo.save(s1.getUsn(), s1);
        assertThat(repo.existsById(new StudentUsn("1XX26CS001"))).isTrue();
        assertThat(repo.findById(new StudentUsn("1XX26CS001"))).contains(s1);
        assertThat(repo.findAll()).hasSize(1);
    }
}
