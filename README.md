# LeaveFlow 2.0 &mdash; Advanced Enterprise Leave Management Platform

A modern, production-grade employee leave management platform built with **Java 17**, **Spring Boot 3.3**, **Spring Security 6**, **Spring Data JPA / Hibernate**, **Flyway**, **MySQL 8.0**, and **Thymeleaf with Bootstrap 5**.

Designed and engineered as a high-caliber portfolio project demonstrating distributed system design principles, robust transactional integrity, optimistic & pessimistic concurrency control, role-based access control (RBAC), immutable audit logging, event-driven in-app notifications, team calendar visualization, dynamic query specifications with server-side pagination, and containerized deployment with GitHub Actions CI.

---

## Table of Contents

1. [Problem Statement & Domain Context](#problem-statement--domain-context)
2. [LeaveFlow 2.0 Architecture & Design](#leaveflow-20-architecture--design)
3. [Domain Models & Database Design (ERD)](#domain-models--database-design-erd)
4. [Leave Request Lifecycle & State Transitions](#leave-request-lifecycle--state-transitions)
5. [Advanced Engineering Features](#advanced-engineering-features)
   - [Concurrency Control & Race Condition Prevention](#concurrency-control--race-condition-prevention)
   - [Leave Policy & Working Days Calculation](#leave-policy--working-days-calculation)
   - [Immutable Audit Trail](#immutable-audit-trail)
   - [Persistent In-App Notifications](#persistent-in-app-notifications)
   - [Team Leave Calendar](#team-leave-calendar)
   - [Dynamic Multi-Criteria Search & Pagination](#dynamic-multi-criteria-search--pagination)
   - [REST API Module](#rest-api-module)
   - [Observability & Request Correlation IDs](#observability--request-correlation-ids)
6. [Technology Stack](#technology-stack)
7. [Security Model & Dual Filter Chains](#security-model--dual-filter-chains)
8. [Local Development & Setup](#local-development--setup)
9. [Running with Docker & Docker Compose](#running-with-docker--docker-compose)
10. [Automated Testing Strategy & Results](#automated-testing-strategy--results)
11. [Continuous Integration (CI Pipeline)](#continuous-integration-ci-pipeline)
12. [Demo Credentials & Seed Data](#demo-credentials--seed-data)
13. [API Reference & Route Matrix](#api-reference--route-matrix)
14. [Engineering Trade-Offs & Architectural Decisions](#engineering-trade-offs--architectural-decisions)
15. [Limitations & Future Roadmap](#limitations--future-roadmap)

---

## Problem Statement & Domain Context

Managing employee time-off requests in growing organizations presents significant engineering and data-integrity challenges:
- **Financial & Compliance Risks:** Inaccurate leave balances, duplicate balance deductions from rapid double-clicks, or missing audit records cause compliance violations and payroll discrepancies.
- **Race Conditions:** Two managers concurrently reviewing the same leave request, or an employee applying for multiple conflicting leaves simultaneously, can corrupt state.
- **Workflow Rigidity:** Traditional systems often treat leave as irreversible once approved. Real-world business policies require employees to cancel upcoming approved vacations with automatic, transactional balance restoration, while strictly prohibiting the cancellation of past leaves.
- **Operational Blindness:** Without immutable audit trails and correlated trace IDs, investigating disputed approvals or diagnosing production errors is nearly impossible.

**LeaveFlow 2.0** solves these challenges using a resilient modular monolith architecture with rigorous transactional boundaries, multi-layered concurrency locks, and transparent business policies.

---

## LeaveFlow 2.0 Architecture & Design

LeaveFlow follows clean MVC and hexagonal layering principles with strict separation of concerns:

```mermaid
graph TD
    subgraph Client Layer
        Browser[Desktop / Mobile Browser]
        ApiClient[External Client / Mobile App]
    end

    subgraph Security Layer
        TraceFilter[TraceIdFilter (MDC Correlation)]
        WebSecurity[Web SecurityFilterChain (Form Login, CSRF)]
        ApiSecurity[API SecurityFilterChain (HTTP Basic, Stateless)]
    end

    subgraph Controller Layer
        WebControllers[MVC Controllers: Employee, Manager, Calendar, Notification]
        ApiControllers[REST Controllers: LeaveRequestApiController]
    end

    subgraph Service Layer
        LeaveService[LeaveService (Lifecycle, Orchestration)]
        PolicyService[LeavePolicyService (Calculations, Limits)]
        AuditService[AuditService (Immutable Logging)]
        NotificationService[NotificationService (In-App Alerts)]
        CalcService[LeaveCalculationService (Calendar / Working Days)]
    end

    subgraph Persistence Layer
        SpringData[Spring Data JPA Repositories]
        LockManager[Pessimistic & Optimistic Concurrency Manager]
        Specifications[Criteria API / JpaSpecificationExecutor]
    end

    subgraph Storage Layer
        MySQL[(MySQL 8.0 / Flyway Migrations)]
        H2[(In-Memory H2 for Fast Integration Testing)]
    end

    Browser --> TraceFilter
    ApiClient --> TraceFilter
    TraceFilter --> WebSecurity
    TraceFilter --> ApiSecurity
    WebSecurity --> WebControllers
    ApiSecurity --> ApiControllers
    WebControllers --> LeaveService
    ApiControllers --> LeaveService
    LeaveService --> PolicyService
    LeaveService --> CalcService
    LeaveService --> AuditService
    LeaveService --> NotificationService
    LeaveService --> SpringData
    SpringData --> LockManager
    SpringData --> Specifications
    LockManager --> MySQL
    Specifications --> MySQL
```

---

## Domain Models & Database Design (ERD)

```mermaid
erDiagram
    USERS ||--o{ LEAVE_BALANCES : "has"
    USERS ||--o{ LEAVE_REQUESTS : "applies"
    USERS ||--o{ LEAVE_REQUESTS : "reviews"
    USERS ||--o{ NOTIFICATIONS : "receives"
    LEAVE_POLICIES ||--o{ LEAVE_BALANCES : "defines"
    LEAVE_REQUESTS ||--o{ AUDIT_EVENTS : "tracked_by"

    USERS {
        bigint id PK
        varchar email UK
        varchar password
        varchar first_name
        varchar last_name
        varchar department
        varchar role
        datetime created_at
    }

    LEAVE_BALANCES {
        bigint id PK
        bigint user_id FK
        varchar leave_type
        int allocated_days
        int used_days
        bigint version "Optimistic Lock"
        datetime updated_at
    }

    LEAVE_POLICIES {
        bigint id PK
        varchar leave_type UK
        varchar display_name
        int default_days
        boolean paid
        boolean exclude_weekends
        boolean active
        varchar description
    }

    LEAVE_REQUESTS {
        bigint id PK
        bigint employee_id FK
        varchar leave_type
        date start_date
        date end_date
        int days_requested
        varchar reason
        varchar status "PENDING, APPROVED, REJECTED, CANCELLED"
        varchar manager_comment
        bigint reviewed_by_id FK
        datetime reviewed_at
        varchar cancelled_by
        datetime cancelled_at
        varchar cancellation_reason
        bigint version "Optimistic Lock"
        datetime created_at
    }

    AUDIT_EVENTS {
        bigint id PK
        varchar event_id UK
        varchar actor_email
        varchar actor_role
        varchar action "CREATED, APPROVED, REJECTED, CANCELLED, BALANCE_ADJUSTED"
        varchar entity_type
        bigint entity_id
        varchar description
        datetime timestamp
    }

    NOTIFICATIONS {
        bigint id PK
        bigint recipient_id FK
        varchar title
        varchar message
        varchar target_url
        boolean is_read
        datetime created_at
    }
```

---

## Leave Request Lifecycle & State Transitions

LeaveFlow enforces a deterministic finite-state machine with explicit transition rules:

```mermaid
stateDiagram-v2
    [*] --> PENDING: Employee Submits Request\n(Balance checked, overlaps verified)
    
    PENDING --> APPROVED: Manager Approves\n(Pessimistic lock on balance,\nbalance deducted, audit & notification)
    PENDING --> REJECTED: Manager Rejects\n(No balance deduction,\naudit & notification)
    PENDING --> CANCELLED: Employee/Manager Cancels\n(0 balance impact,\naudit & notification)
    
    APPROVED --> CANCELLED: Cancel Approved Leave\n(Enforced: StartDate > Today;\nBalance transactionally restored)
    
    APPROVED --> [*]: Leave Concluded
    REJECTED --> [*]: Terminal State
    CANCELLED --> [*]: Terminal State
```

### Transition Policy Matrix:
| From State | Triggered Action | Permitted Actor | Conditions / Policies | Side Effects |
| :--- | :--- | :--- | :--- | :--- |
| *None* | `SUBMIT` | Employee | EndDate &ge; StartDate, No overlapping request, Balance available | Creates `PENDING` request, notifies managers |
| `PENDING` | `APPROVE` | Manager | Revalidates balance under lock | Deducts days from balance, records audit, notifies employee |
| `PENDING` | `REJECT` | Manager | Request is in `PENDING` state | Records reason in audit, 0 balance deduction, notifies employee |
| `PENDING` | `CANCEL` | Employee / Mgr | Requester owns request (or is Manager) | Transition to `CANCELLED`, 0 balance deduction, audit logged |
| `APPROVED` | `CANCEL` | Employee / Mgr | `startDate` must be strictly in the future (`> today`) | Restores deducted days to balance under lock, notifies parties |
| `APPROVED` | `CANCEL` | Employee / Mgr | `startDate` &le; `today` | **DENIED (400):** Cannot cancel ongoing or past approved leaves |
| `REJECTED` | *Any* | - | Terminal state | **DENIED (400):** State cannot be altered |
| `CANCELLED`| *Any* | - | Terminal state | **DENIED (400):** State cannot be altered |

---

## Advanced Engineering Features

### Concurrency Control & Race Condition Prevention
1. **Pessimistic Locking (`PESSIMISTIC_WRITE`):**
   - Implemented via `@Lock(LockModeType.PESSIMISTIC_WRITE)` in `LeaveBalanceRepository.findWithLockByUserIdAndLeaveType`.
   - Prevents duplicate balance deductions or negative balances when multiple concurrent approvals occur simultaneously.
2. **Optimistic Locking (`@Version`):**
   - Both `LeaveRequest` and `LeaveBalance` entities include `@Version private Long version;`.
   - If two managers attempt to modify the same request record concurrently, Hibernate detects the version mismatch and aborts the conflicting transaction with an `OptimisticLockingFailureException`.

### Leave Policy & Working Days Calculation
- Flexible calculation strategy supporting both **calendar-day** and **working-day (weekend exclusion)** metrics.
- `LeavePolicy` entity allows administrators to toggle `excludeWeekends` per leave type (e.g. Sick Leave vs Annual Leave).
- `LeaveCalculationService` verifies valid date spans, handles single-day requests, and calculates duration accurately.

### Immutable Audit Trail
- Every critical state change (`REQUEST_CREATED`, `REQUEST_APPROVED`, `REQUEST_REJECTED`, `REQUEST_CANCELLED`, `BALANCE_ADJUSTED`) writes an immutable record to the `audit_events` table.
- Stores UUID `eventId`, actor email, role, target entity type & ID, timestamp, and human-readable description.
- Protected by database constraints and accessible exclusively to `ROLE_MANAGER` via `/manager/audit-logs`.

### Persistent In-App Notifications
- Automatically generates real-time notifications for employees (on approval, rejection, or manager actions) and managers (on new submissions or cancellations).
- Includes unread status counters in the global navigation bar, deep-linking directly to the affected leave request.
- Endpoint `/notifications/{id}/read` safely validates recipient ownership before updating status.

### Team Leave Calendar
- Accessible at `/calendar` for all authenticated users to prevent understaffing and schedule conflicts.
- Interactive month-by-month navigation displaying all approved team leaves organized by date.
- Color-coded by leave type with employee name and day badges.

### Dynamic Multi-Criteria Search & Pagination
- Manager portal includes a dedicated search console at `/manager/requests`.
- Powered by Spring Data JPA `Specification` (`LeaveRequestSpecifications`) executing dynamic `CriteriaBuilder` queries:
  - Employee name or email substring search
  - Status filter (`PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`)
  - Leave type filter
  - Start date & End date boundary filters
- Implements server-side pagination with clean URL parameters and sorting.

### REST API Module
- Full set of RESTful endpoints under `/api/v1/` exposing:
  - `GET /api/v1/leave-requests/my` (Paginated list of own requests)
  - `POST /api/v1/leave-requests` (Submit new leave request with `@Valid` DTO)
  - `GET /api/v1/leave-requests/{id}` (View details with ownership checks)
  - `POST /api/v1/leave-requests/{id}/cancel` (Self-service cancellation)
  - `GET /api/v1/leave-requests/pending` (Manager pending queue)
  - `POST /api/v1/leave-requests/{id}/review` (Manager approval / rejection)
  - `GET /api/v1/balances/my` (Current user balances)
- Returns RFC 7807 problem details on exceptions via `RestExceptionHandler`.

### Observability & Request Correlation IDs
- `TraceIdFilter` automatically inspects incoming requests for an `X-Request-ID` header (or generates a random UUID).
- Binds `traceId` to SLF4J's Mapped Diagnostic Context (MDC) and attaches it to the response header `X-Trace-ID`.
- Integrates Spring Boot Actuator (`/actuator/health`, `/actuator/info`).

---

## Security Model & Dual Filter Chains

LeaveFlow 2.0 implements **dual `SecurityFilterChain` beans** to provide appropriate security postures for Web UI vs REST API:

```
+-----------------------------------------------------------------------------------------+
|                                      HTTP Request                                       |
+-----------------------------------------------------------------------------------------+
                                             |
                                             v
                              +------------------------------+
                              |   TraceIdFilter (MDC UUID)   |
                              +------------------------------+
                                             |
                      +----------------------+----------------------+
                      | (URL matches /api/**)                       | (URL matches /**)
                      v                                             v
     +----------------------------------+          +----------------------------------+
     | @Order(1) apiSecurityFilterChain |          | @Order(2) webSecurityFilterChain |
     +----------------------------------+          +----------------------------------+
     | - Stateless (SessionCreation     |          | - Stateful HTTP Session          |
     |   Policy = STATELESS)            |          | - Full CSRF Protection (Forms)   |
     | - HTTP Basic Authentication      |          | - Form Login (/login)            |
     | - CSRF Disabled (token/header)   |          | - 302 Redirect on Unauth         |
     | - 401 Unauthorized on Failure    |          | - Access Denied Handler (403)    |
     +----------------------------------+          +----------------------------------+
```

### Authorization Access Matrix:
| Path Pattern | Allowed Role / Authority | Notes |
| :--- | :--- | :--- |
| `/css/**`, `/js/**`, `/images/**`, `/favicon.ico` | `permitAll()` | Static web assets |
| `/login`, `/access-denied`, `/error` | `permitAll()` | Authentication & error pages |
| `/actuator/health`, `/actuator/info` | `permitAll()` | Liveness & readiness probes |
| `/employee/**`, `/leave-requests/new` | `ROLE_EMPLOYEE` | Employee self-service |
| `/manager/**` | `ROLE_MANAGER` | Approval queue, audit logs, policies |
| `/calendar`, `/notifications/**` | `AUTHENTICATED` | Shared authenticated features |
| `/api/v1/**` | `AUTHENTICATED` | Enforces ownership in service layer |

---

## Local Development & Setup

### Prerequisites
- **JDK 17** or higher (`java -version`)
- **Maven 3.8+** (`mvn -v`)
- **MySQL 8.0** (optional; the test suite runs on an embedded H2 database automatically)

### Step 1: Clone Repository
```bash
git clone https://github.com/your-username/leaveflow.git
cd leaveflow
```

### Step 2: Configure Database (Optional for MySQL)
Edit `src/main/resources/application.properties` (or provide environment variables):
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/leaveflow?createDatabaseIfNotExist=true&useSSL=false
spring.datasource.username=root
spring.datasource.password=your_password
```

### Step 3: Run Database Migrations & Compile
Flyway will automatically execute `V1__init_schema.sql` and `V2__leaveflow_v2_upgrade.sql` on startup:
```bash
mvn clean compile
```

### Step 4: Run the Application
```bash
mvn spring-boot:run
```
Access the application at `http://localhost:8080`.

---

## Running with Docker & Docker Compose

LeaveFlow provides production-ready containerization via a multi-stage `Dockerfile` and `docker-compose.yml`:

### 1. Configure Environment
```bash
cp .env.example .env
```

### 2. Start Services
```bash
docker compose up --build -d
```
This automatically boots:
1. `leaveflow-mysql`: MySQL 8.0 with persistent volume `leaveflow_mysql_data` and healthcheck.
2. `leaveflow-app`: Multi-stage built Spring Boot JAR running under an unprivileged `leaveflow` user.

### 3. Verify Health & Logs
```bash
docker compose ps
docker compose logs -f leaveflow-app
curl http://localhost:8080/actuator/health
```

### 4. Stop Services
```bash
docker compose down
```

---

## Automated Testing Strategy & Results

The test suite covers unit, integration, MVC slice, and security validation without mocked shortcuts.

### Verified Test Summary (46 Tests, 0 Failures):
```
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.example.leaveflow.controller.api.LeaveRequestApiControllerIntegrationTest -> 4 passed
[INFO] Running com.example.leaveflow.controller.AuthControllerIntegrationTest -> 4 passed
[INFO] Running com.example.leaveflow.controller.EmployeeControllerTest -> 2 passed
[INFO] Running com.example.leaveflow.controller.LeaveRequestControllerTest -> 1 passed
[INFO] Running com.example.leaveflow.controller.ManagerControllerTest -> 2 passed
[INFO] Running com.example.leaveflow.LeaveWorkflowIntegrationTest -> 11 passed
[INFO] Running com.example.leaveflow.service.LeaveCalculationServiceTest -> 7 passed
[INFO] Running com.example.leaveflow.service.LeaveServiceTest -> 12 passed
[INFO] Running com.example.leaveflow.service.UserServiceTest -> 3 passed
[INFO] 
[INFO] Results:
[INFO] Tests run: 46, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Key Test Categories:
- **`LeaveWorkflowIntegrationTest` (11 tests):** Verifies end-to-end database transactions, overlap prevention, pessimistic balance locking, self-service cancellation, future-approved cancellation balance restoration, and cross-user authorization enforcement.
- **`LeaveServiceTest` (12 tests):** Unit tests for all business logic, optimistic locking rollback, invalid status transitions, and audit trail dispatching.
- **`LeaveCalculationServiceTest` (7 tests):** Boundary testing for same-day leave, cross-month leave, and weekend exclusion calculations.
- **`LeaveRequestApiControllerIntegrationTest` (4 tests):** Tests REST API serialization, HTTP Basic authentication, and RFC 7807 error responses.

To execute tests locally:
```bash
mvn clean test
```

---

## Continuous Integration (CI Pipeline)

The repository includes a GitHub Actions workflow located at `.github/workflows/ci.yml`:
- Triggered on every `push` and `pull_request` targeting `master` or `main`.
- Matrix test on **Eclipse Temurin JDK 17**.
- Caches Maven repository dependencies.
- Runs `mvn clean test --batch-mode`.
- Runs `mvn package -DskipTests --batch-mode`.
- Automatically publishes Surefire test reports as downloadable artifacts.

---

## Demo Credentials & Seed Data

On startup, `DataInitializer` seeds test accounts and initial leave allocations if the database is empty:

| Full Name | Role | Email | Password | Initial Balances |
| :--- | :--- | :--- | :--- | :--- |
| **Sarah Connor** | Employee | `employee@leaveflow.com` | `password` | 20 Annual, 10 Sick, 5 Casual, 10 Unpaid |
| **John Doe** | Employee | `john.doe@leaveflow.com` | `password` | 20 Annual, 10 Sick, 5 Casual, 10 Unpaid |
| **Alice Smith** | Manager | `manager@leaveflow.com` | `password` | 25 Annual, 10 Sick, 5 Casual, 10 Unpaid |

---

## API Reference & Route Matrix

### Web UI Endpoints
| HTTP Method | Path | Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/login` | Public | Authentication page |
| `GET` | `/employee/dashboard` | Employee | Personal dashboard & leave balances |
| `GET` | `/leave-requests/new` | Employee | Leave request application form |
| `POST` | `/leave-requests` | Employee | Submit new leave application |
| `GET` | `/leave-requests/{id}` | Authenticated | View request details & timeline |
| `POST` | `/leave-requests/{id}/cancel` | Authenticated | Cancel request (PENDING or future APPROVED) |
| `GET` | `/manager/dashboard` | Manager | Pending approval queue |
| `GET` | `/manager/requests` | Manager | Multi-criteria search & paginated request list |
| `GET` | `/manager/audit-logs` | Manager | Immutable audit log viewer |
| `GET` | `/manager/policies` | Manager | Leave policy rules configuration |
| `POST` | `/manager/requests/{id}/approve` | Manager | Approve request with balance deduction |
| `POST` | `/manager/requests/{id}/reject` | Manager | Reject request with manager comment |
| `GET` | `/calendar` | Authenticated | Cross-team approved leave calendar |
| `GET` | `/notifications` | Authenticated | In-app notification center |

### REST API Endpoints (HTTP Basic Auth)
| HTTP Method | Endpoint | Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/leave-requests/my` | Authenticated | Paginated list of current user's requests |
| `POST` | `/api/v1/leave-requests` | Authenticated | Submit a new request via JSON payload |
| `GET` | `/api/v1/leave-requests/{id}` | Authenticated | Retrieve request details (ownership checked) |
| `POST` | `/api/v1/leave-requests/{id}/cancel` | Authenticated | Cancel request |
| `GET` | `/api/v1/leave-requests/pending` | Manager | View all pending requests |
| `POST` | `/api/v1/leave-requests/{id}/review` | Manager | Approve or reject a request |
| `GET` | `/api/v1/balances/my` | Authenticated | Get current leave balances |

---

## Engineering Trade-Offs & Architectural Decisions

1. **Modular Monolith vs. Microservices:**
   - *Decision:* Retained a single modular monolith rather than splitting into separate auth, leave, and notification microservices.
   - *Rationale:* For an enterprise HR tool of this scale, distributed transactions (Sagas/2PC) introduce unnecessary operational complexity, network latency, and eventual consistency risks. Monolithic transactions guarantee that leave deductions, notifications, and audit records succeed or roll back atomically.
2. **Pessimistic Locking vs. Optimistic Locking on Balances:**
   - *Decision:* Used Pessimistic Write Locking (`PESSIMISTIC_WRITE`) for balance modifications during approval and cancellation, paired with Optimistic Locking (`@Version`) for stale-read detection.
   - *Rationale:* High concurrency on managerial approval queues could cause frequent optimistic retry loops. Pessimistic row-level locking serializes concurrent approvals cleanly at the database level.
3. **Dual Security Filter Chains:**
   - *Decision:* Separated `/api/**` (stateless, HTTP Basic, CSRF disabled) from `/**` (stateful session, Form Login, CSRF enabled).
   - *Rationale:* Eliminates CSRF vulnerabilities on browser web forms while providing standard stateless REST API access without requiring complex session cookie forwarding in API clients.

---

## Limitations & Future Roadmap

- **Multi-Level Approval Hierarchies:** Currently supports single-tier manager approval. Future versions can support departmental head + HR multi-stage approvals.
- **Email Notifications:** In-app notifications are fully implemented. Integration with Spring Boot Mail / SendGrid for external email alerts can be toggled via Spring profiles.
- **Public Holiday Calendar Integration:** Leave duration currently supports calendar days and weekend exclusions; an external holiday API (or corporate holiday table) can be integrated into `LeaveCalculationService`.

---

## License

This project is licensed under the MIT License.
