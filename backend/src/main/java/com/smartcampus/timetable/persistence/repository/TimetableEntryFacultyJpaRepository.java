package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.TimetableEntryFacultyEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableEntryFacultyJpaRepository extends JpaRepository<TimetableEntryFacultyEntity, UUID> {

    @EntityGraph(attributePaths = {"facultyAssignment", "facultyAssignment.teacher", "facultyAssignment.subject"})
    List<TimetableEntryFacultyEntity> findByTimetableEntryIdOrderByDisplayOrderAsc(UUID timetableEntryId);

    @EntityGraph(attributePaths = {"facultyAssignment", "facultyAssignment.teacher", "facultyAssignment.subject"})
    List<TimetableEntryFacultyEntity> findByTimetableEntryIdInOrderByDisplayOrderAsc(Collection<UUID> timetableEntryIds);

    void deleteByTimetableEntryId(UUID timetableEntryId);
}
