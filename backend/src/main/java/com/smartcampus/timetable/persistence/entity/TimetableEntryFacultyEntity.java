package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Additional co-faculty assigned to a single timetable entry (e.g. two lecturers in a lab slot).
 */
@Entity
@Table(name = "timetable_entry_faculty")
public class TimetableEntryFacultyEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "timetable_entry_id", nullable = false)
    private TimetableEntryEntity timetableEntry;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_assignment_id", nullable = false)
    private FacultyAssignmentEntity facultyAssignment;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 1;

    protected TimetableEntryFacultyEntity() {
    }

    public TimetableEntryFacultyEntity(
            UUID id,
            TimetableEntryEntity timetableEntry,
            FacultyAssignmentEntity facultyAssignment,
            int displayOrder
    ) {
        this.id = id;
        this.timetableEntry = timetableEntry;
        this.facultyAssignment = facultyAssignment;
        this.displayOrder = displayOrder;
    }

    public UUID getId() { return id; }
    public TimetableEntryEntity getTimetableEntry() { return timetableEntry; }
    public FacultyAssignmentEntity getFacultyAssignment() { return facultyAssignment; }
    public int getDisplayOrder() { return displayOrder; }
}
