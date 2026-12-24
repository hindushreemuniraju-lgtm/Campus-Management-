package com.smartcampus.common.util;

import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.exception.DuplicateUsnException;
import com.smartcampus.student.domain.Student;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Educational & domain service demonstrating Java Collections, Stream API,
 * {@link Comparator}, and duplicate USN detection over in-memory student lists.
 */
public final class StudentDirectoryService {

    private static final Comparator<Student> BY_NAME_THEN_USN =
            Comparator.comparing(Student::getFullName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(s -> s.getUsn().value());

    private StudentDirectoryService() {
    }

    public static List<Student> filterActiveSortedByName(Collection<Student> students) {
        return students.stream()
                .filter(student -> student.getStatus() == StudentStatus.ACTIVE)
                .sorted(BY_NAME_THEN_USN)
                .toList();
    }

    public static Optional<Student> findByUsn(Collection<Student> students, StudentUsn usn) {
        if (usn == null) {
            return Optional.empty();
        }
        return students.stream()
                .filter(student -> student.getUsn().equals(usn))
                .findFirst();
    }

    public static Map<StudentStatus, List<Student>> groupByStatus(Collection<Student> students) {
        return students.stream()
                .collect(Collectors.groupingBy(Student::getStatus));
    }

    public static void ensureNoDuplicateUsns(Collection<Student> students) {
        Set<StudentUsn> seen = new HashSet<>();
        for (Student student : students) {
            if (!seen.add(student.getUsn())) {
                throw new DuplicateUsnException(student.getUsn().value());
            }
        }
    }
}
