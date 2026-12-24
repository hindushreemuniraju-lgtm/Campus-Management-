# SmartCampus — Collections & Generics Guide

- **Production/Domain Usage:** `StudentDirectoryService` uses `HashSet` for O(1) duplicate USN detection (`ensureNoDuplicateUsns`) and `Map<StudentStatus, List<Student>>` for grouping.
- **Educational Generic Repository:** `InMemoryRepository<T, ID>` and `CrudMemoryRepository<T, ID>` demonstrate generic type parameters, `LinkedHashMap`, `Optional<T>`, and unmodifiable defensive copies (`List.copyOf`). *(Phase 3 replaces this with Spring Data JPA `JpaRepository<T, ID>`.)*
- **Learning Lab:** `CollectionsAndGenericsDemo.java` demonstrates `List`, `LinkedHashSet`, `HashMap`, `ArrayDeque`, and generic `Box<T>`.
