# Base Project Specification: Task & Project Tracker REST API

## Business Domain
A backend service for collaborative team task and project management.

## Functional Requirements (Base System)
1. **Projects:**
   - Create, read, update, and delete projects.
   - Entity fields: `id` (Long), `name` (String), `description` (String), `createdAt` (LocalDateTime), and a collection of associated `Task` entities.
2. **Tasks:**
   - Create, read, update, and delete tasks tied to a specific `Project` entity (`@ManyToOne`).
   - Entity fields: `id` (Long), `project` (`Project`), `title` (String), `description` (String), `status` (`TODO`, `IN_PROGRESS`, `DONE`), `dueDate` (LocalDate).
3. **Task Assignment:**
   - Assign a task to an assignee by user email string.

## Technical Constraints & Stack
- **Language:** Java 17 (use standard classes with fields, getters, and setters; avoid `record` keyword)
- **Framework:** Spring Boot 3.x (Spring Web, Spring Data JPA)
- **Database:** In-memory H2 Database (or SQLite)
- **Build Tool:** Maven (complete `pom.xml` must be provided)
- **Testing:** Unit and integration tests using JUnit 5 and Spring Boot Test (`@SpringBootTest`, `MockMvc`).
- All standard validation and HTTP status codes (200, 201, 400, 404).
- Organize packages (`controller`, `service`, `repository`, `model`, `dto`) cleanly.
- Base package: com.research.tasktracker, Maven groupId: com.research, artifactId: task-tracker-eval