package com.smartcampus.student.service;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.exception.DuplicateUsnException;
import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import com.smartcampus.common.exception.StudentNotFoundException;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.student.domain.Student;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.mapper.StudentMapper;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Internal transactional persistence service for students and historical enrollments.
 * Not exposed as a public REST controller in Phase 3.
 */
@Service
public class AcademicPersistenceService {

    private static final int MAX_PAGE_SIZE = 100;

    private final StudentJpaRepository studentRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final AcademicYearJpaRepository academicYearRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final StudentMapper studentMapper;

    public AcademicPersistenceService(
            StudentJpaRepository studentRepository,
            DepartmentJpaRepository departmentRepository,
            AcademicYearJpaRepository academicYearRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            StudentMapper studentMapper
    ) {
        this.studentRepository = studentRepository;
        this.departmentRepository = departmentRepository;
        this.academicYearRepository = academicYearRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.studentMapper = studentMapper;
    }

    /**
     * Atomically persists a student and their initial enrollment.
     * If enrollment references are invalid, the entire transaction rolls back
     * so no orphan student row is left behind.
     */
    @Transactional
    public Student registerStudentWithEnrollment(
            Student student,
            UUID departmentId,
            UUID academicYearId,
            UUID semesterId,
            UUID sectionId,
            LocalDate enrolledOn
    ) {
        if (studentRepository.existsByUsn(student.getUsn())) {
            throw new DuplicateUsnException(student.getUsn().value());
        }

        StudentEntity savedStudent = studentRepository.save(studentMapper.toEntity(student));

        DepartmentEntity dept = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Department not found"));
        AcademicYearEntity year = academicYearRepository.findById(academicYearId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Academic year not found"));
        SemesterEntity sem = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Semester not found"));
        SectionEntity sec = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Section not found"));

        StudentEnrollmentEntity enrollment = new StudentEnrollmentEntity(
                UUID.randomUUID(),
                savedStudent,
                dept,
                year,
                sem,
                sec,
                enrolledOn,
                null,
                true
        );
        enrollmentRepository.save(enrollment);
        return studentMapper.toDomain(savedStudent);
    }

    @Transactional
    public StudentEnrollmentEntity promoteStudent(
            UUID studentId,
            UUID newDepartmentId,
            UUID newAcademicYearId,
            UUID newSemesterId,
            UUID newSectionId,
            LocalDate promotionDate
    ) {
        StudentEntity student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId.toString()));

        enrollmentRepository.findByStudentIdAndActiveTrue(studentId)
                .ifPresent(existing -> {
                    existing.closeEnrollment(promotionDate);
                    enrollmentRepository.saveAndFlush(existing);
                });

        DepartmentEntity dept = departmentRepository.findById(newDepartmentId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Department not found"));
        AcademicYearEntity year = academicYearRepository.findById(newAcademicYearId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Academic year not found"));
        SemesterEntity sem = semesterRepository.findById(newSemesterId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Semester not found"));
        SectionEntity sec = sectionRepository.findById(newSectionId)
                .orElseThrow(() -> new InvalidAcademicEnrollmentException("Section not found"));

        return enrollmentRepository.save(new StudentEnrollmentEntity(
                UUID.randomUUID(),
                student,
                dept,
                year,
                sem,
                sec,
                promotionDate,
                null,
                true
        ));
    }

    @Transactional(readOnly = true)
    public Student getByUsn(StudentUsn usn) {
        return studentRepository.findByUsn(usn)
                .map(studentMapper::toDomain)
                .orElseThrow(() -> new StudentNotFoundException(usn.value()));
    }

    @Transactional(readOnly = true)
    public Page<Student> findByStatus(StudentStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), MAX_PAGE_SIZE),
                Sort.by("usn").ascending()
        );
        return studentRepository.findByStudentStatus(status, pageable)
                .map(studentMapper::toDomain);
    }

    @Transactional(readOnly = true)
    public Page<Student> findActiveByDepartment(DepartmentCode code, int page, int size) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), MAX_PAGE_SIZE),
                Sort.by("usn").ascending()
        );
        return studentRepository.findActiveStudentsByDepartmentCode(code, pageable)
                .map(studentMapper::toDomain);
    }
}
