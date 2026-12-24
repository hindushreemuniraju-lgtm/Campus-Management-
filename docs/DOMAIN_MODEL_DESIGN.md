# SmartCampus — Domain Model Design (Phase 2)

## 1. Design Principles
- **Separation of Concerns:** Authentication credentials (`users`, passwords) are strictly separated from academic domain models (`Person`, `Student`, `Teacher`).
- **Inheritance vs Composition:** `Student` and `Teacher` extend `Person` because both *are* institutional persons sharing identity (`id`, `firstName`, `lastName`, `email`, `mobileNumber`, `equals`/`hashCode`). Teaching assignments (`FacultyAssignment`) and enrollments (`StudentEnrollment`) use **composition** rather than bloating `Teacher` or `Student`.
- **Immutable Value Objects (Java `record`):** `StudentUsn`, `FacultyId`, `DepartmentCode`, `SubjectCode`, `EmailAddress`, `AcademicPeriod`.

## 2. Mermaid UML Class Diagram

```mermaid
classDiagram
    class Person {
        <<abstract>>
        -UUID id
        -String firstName
        -String lastName
        -EmailAddress email
        -String mobileNumber
        +getRole()* UserRole
    }
    class Student {
        -StudentUsn usn
        -LocalDate dateOfBirth
        -StudentStatus status
        +calculateAgeYears(Clock) int
    }
    class Teacher {
        -FacultyId facultyId
        -DepartmentCode departmentCode
        -String designation
        -TeacherStatus status
    }
    class ParentGuardian {
        -UUID id
        -String fullName
        -String mobileNumber
        -boolean whatsappConsentGiven
    }
    class Department {
        -UUID id
        -DepartmentCode code
        -String name
        -boolean active
    }
    class Subject {
        -UUID id
        -SubjectCode code
        -String name
        -int credits
        -SubjectType type
    }
    class AcademicYear {
        -UUID id
        -String label
        -AcademicPeriod period
    }
    class Semester {
        -UUID id
        -UUID academicYearId
        -int semesterNumber
    }
    class Section {
        -UUID id
        -DepartmentCode departmentCode
        -UUID semesterId
        -String name
    }
    class StudentEnrollment {
        -UUID id
        -StudentUsn studentUsn
        -UUID semesterId
        -UUID sectionId
        -boolean active
    }
    class FacultyAssignment {
        -UUID id
        -FacultyId facultyId
        -SubjectCode subjectCode
        -UUID sectionId
    }

    Person <|-- Student
    Person <|-- Teacher
    Student "1" --> "0..*" StudentEnrollment : enrolled_in
    Student "1" -- "0..*" ParentGuardian : guardian
    Teacher "1" --> "0..*" FacultyAssignment : assigned
    Department "1" --> "0..*" Section : contains
    AcademicYear "1" --> "1..*" Semester : contains
    Semester "1" --> "1..*" Section : contains
    Subject "1" --> "0..*" FacultyAssignment : taught_via
```
