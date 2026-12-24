# SmartCampus — OOP Concepts Guide

- **Encapsulation:** Private fields + validated constructors/mutators in `Person`, `Student`, `Teacher`, `Department`, `Subject`.
- **Abstraction & Inheritance:** `abstract class Person` defines `getRole()` implemented by `Student` and `Teacher`.
- **Interfaces & Strategy Pattern:** `UsnValidationPolicy` allows institutional USN formats to change without modifying `Student` (Open/Closed Principle).
- **Java `record` Value Objects:** `StudentUsn`, `FacultyId`, `DepartmentCode`, `SubjectCode`, `EmailAddress`, `AcademicPeriod` provide immutability, compact constructor validation, and `equals`/`hashCode`.
- **Composition over Inheritance:** `StudentEnrollment` and `FacultyAssignment` model M:N relationships cleanly.
- **SOLID Principles:** Single Responsibility (`AttendanceCalculator` vs `Student`), Open/Closed (`UsnValidationPolicy`), Liskov Substitution (`Student`/`Teacher` as `Person`), Interface Segregation (`InMemoryRepository`), Dependency Inversion (`Clock` & `UsnValidationPolicy` injection).
