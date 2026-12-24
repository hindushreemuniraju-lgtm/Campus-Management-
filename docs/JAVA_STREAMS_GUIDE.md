# SmartCampus — Java Streams & Lambdas Guide

- **Domain Usage (`StudentDirectoryService`):**
  - `filter()` + `sorted()` with `Comparator.comparing(Student::getFullName, String.CASE_INSENSITIVE_ORDER).thenComparing(...)`
  - `findFirst()` returning `Optional<Student>`
  - `Collectors.groupingBy(Student::getStatus)`
- **Learning Lab:** `StreamsRecordsSortingDemo.java` demonstrates filtering, mapping with method references (`StudentRow::name`), and sorting.
- **Note:** Parallel streams are avoided for small in-memory collections to prevent fork-join overhead.
