# SmartCampus — Java Learning Checklist

| Category | Concept | Meaning & Purpose | SmartCampus Application | Phase | Separate Example? |
|---|---|---|---|---|---|
| **Fundamentals** | Variables, Primitives & References | Store values vs object references | Student IDs, attendance flags, DTOs | Phase 2 | Yes |
| **Fundamentals** | Operators, Conditionals & Switch | Control flow & branching | Attendance eligibility & role routing | Phase 2 | Yes |
| **Fundamentals** | Loops, Arrays & Multidimensional Arrays | Iteration & fixed grids | Timetable grid & batch row iteration | Phase 2 | Yes |
| **Fundamentals** | Strings & `StringBuilder` | Immutable text vs mutable builder | Temporary password generation (`RAH15082007`) | Phase 2 | No |
| **Fundamentals** | Methods, Overloading & Varargs | Reusable behavior & flexible signatures | Validation helpers & query builders | Phase 2 | Yes |
| **OOP** | Classes, Objects & Constructors | Blueprints & state initialization | `Student`, `Teacher`, `ClassSession` | Phase 2 | No |
| **OOP** | Encapsulation, Access Modifiers & Packages | Hide internal state & organize modules | Feature packages (`com.smartcampus.*`) | Phase 1–2 | No |
| **OOP** | Inheritance, `super`, `this`, Abstract Classes | Shared base contracts | Base entity audit fields (`createdAt`) | Phase 3 | Yes |
| **OOP** | Polymorphism & Interfaces | Multiple implementations behind one contract | `NotificationProvider` (Mock vs WhatsApp) | Phase 10 | No |
| **OOP** | `static`, `final`, Composition & Aggregation | Constants, immutability & has-a design | Service dependencies & domain models | Phase 2 | No |
| **OOP** | Nested Classes & Java `record` | Scoped helpers & immutable data carriers | `ApiResponse<T>`, `ApiError`, `HealthStatusResponse` | Phase 1 | No |
| **Intermediate** | Checked/Unchecked & Custom Exceptions | Structured error handling | `GlobalExceptionHandler`, `AttendanceLockedException` | Phase 1 & 8 | No |
| **Intermediate** | `try-with-resources` | Auto-close streams & connections | Excel/CSV `InputStream` parsing | Phase 4 | No |
| **Intermediate** | Collections (`List`, `Map`, `Set`, `Queue`) | Dynamic data structures | Student rosters, conflict maps, outbox queues | Phase 2–6 | Yes |
| **Intermediate** | Generics, `Comparable`, `Comparator` | Type safety & custom sorting | `ApiResponse<T>`, sorting timetables by period | Phase 1 & 6 | No |
| **Intermediate** | Enums, Wrappers, Autoboxing, `Optional`, Regex | Safe constants, null-safety & pattern matching | `AttendanceStatus`, `Role`, USN regex validation | Phase 3–4 | No |
| **Advanced** | Lambdas, Functional Interfaces & Method Refs | Concise behavior passing | Spring Security config & validation filters | Phase 1 & 4 | No |
| **Advanced** | Stream API | Declarative collection pipelines | Calculating subject attendance percentages | Phase 7 | No |
| **Advanced** | Java I/O, NIO & Serialization Concepts | File processing & JSON mapping (avoid native Java deserialization of untrusted bytes) | CSV/Excel bulk upload & Jackson JSON | Phase 4 | Yes |
| **Advanced** | Date & Time API (`Instant`, `Clock`, `ZonedDateTime`) | Timezone-safe temporal logic | UTC storage, `Asia/Kolkata` display, 24h lock | Phase 1 & 8 | No |
| **Advanced** | Multithreading, Sync, Locks, `ExecutorService`, `CompletableFuture`, Concurrent Collections, Virtual Threads | Safe concurrent & async execution | Async WhatsApp outbox worker | Phase 10 | Yes |
| **Advanced** | Annotations & Reflection | Metadata & framework wiring | `@RestController`, `@Valid`, `@Transactional` | Phase 1–3 | Yes |
| **Advanced** | Networking, `HttpClient`, JDBC, `PreparedStatement` & Transactions | DB & external API communication | `JdbcTemplate` health check, Meta Cloud API | Phase 1 & 10 | No |
| **Advanced** | JVM, Stack/Heap, GC, Class Loading, Modules | Runtime memory & performance tuning | `-XX:+UseZGC`, HikariCP sizing | Phase 11 | Yes |
| **Advanced** | Unit Testing, Design Patterns & SOLID | Maintainable, testable software | JUnit 5, Mockito, Outbox, Strategy, DI | Phase 1–11 | No |
| **Enterprise** | Spring Boot, IoC/DI, MVC, Security, JPA, Hibernate, DTOs, Validation, Logging, Integration Testing | Production backend stack | Complete SmartCampus backend | Phase 1–12 | No |
