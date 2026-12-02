# LeaveFlow &mdash; Smart Employee Leave Management & Workforce Planning System

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen.svg)]()
[![Tests](https://img.shields.io/badge/tests-82%2F82%20passed-success.svg)]()
[![Java](https://img.shields.io/badge/Java-17%20LTS-orange.svg)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-blue.svg)]()
[![Security](https://img.shields.io/badge/Spring%20Security-6.3-green.svg)]()
[![Database](https://img.shields.io/badge/MySQL-8.0-blue.svg)]()
[![License](https://img.shields.io/badge/License-MIT-lightgrey.svg)](LICENSE)

> **Final-Year Engineering Major Project**  
> Complete, professional, database-backed enterprise workforce leave lifecycle platform designed and built for academic evaluation, technical interviews, and production portfolio presentation.

---

## Academic Project Documentation
Comprehensive academic major project documentation is available in the [`docs/`](docs/) directory:
- 📄 **[Full Academic Project Report & Specification](docs/PROJECT_REPORT.md)** — All 23 academic report sections including Abstract, Problem Statement, Software Requirements Specification (SRS), 5 Mermaid UML Diagrams (Architecture, Use-Case, ERD, Class, Sequence), Relational Data Dictionary, Security Analysis, and Verified Test Results.

---

## Table of Contents
1. [Project Overview & Vision](#project-overview--vision)
2. [User Roles & Access Control Matrix](#user-roles--access-control-matrix)
3. [Core Business Modules](#core-business-modules)
4. [System Architecture & Design](#system-architecture--design)
5. [Database Design (ERD) & Migrations](#database-design-erd--migrations)
6. [Leave Request State Machine](#leave-request-state-machine)
7. [Advanced Engineering Features](#advanced-engineering-features)
   - [Deterministic Working-Day Engine with Public Holiday Exclusion](#deterministic-working-day-engine-with-public-holiday-exclusion)
   - [Pessimistic Concurrency Locking on Balances](#pessimistic-concurrency-locking-on-balances)
   - [Managerial Team Conflict Warning Alerts](#managerial-team-conflict-warning-alerts)
   - [Operational Reports & RFC 4180 Streaming CSV Exports](#operational-reports--rfc-4180-streaming-csv-exports)
   - [Immutable Cryptographic Audit Logging](#immutable-cryptographic-audit-logging)
8. [Technology Stack](#technology-stack)
9. [Local Development & Setup Guide](#local-development--setup-guide)
10. [Docker & Containerized Deployment](#docker--containerized-deployment)
11. [Automated Verification & Test Matrix](#automated-verification--test-matrix)
12. [Demo Scenario & Seed Credentials](#demo-scenario--seed-credentials)
13. [Complete Route & Security Matrix](#complete-route--security-matrix)
14. [License](#license)

---

## Project Overview & Vision

Managing employee time-off through emails, paper forms, and isolated spreadsheets introduces severe operational hazards:
- **Balance Inconsistencies:** Discrepancies between HR records, manager tallies, and employee expectations.
- **Race Hazards:** Concurrent approvals or double-clicks causing negative balances or double-deductions.
- **Absence Blindness:** Managers approving requests in isolation without visibility into parallel leaves within the same project team.
- **Lack of Governance:** Manual quota changes made without mandatory audit rationales.

**LeaveFlow** delivers a unified web-based application built on **Java 17**, **Spring Boot 3.3.4**, **Spring Security 6**, **Spring Data JPA/Hibernate**, and **MySQL 8**. It coordinates the leave lifecycle across three corporate tiers: **Employees**, **Managers**, and **HR Administrators**.

---

## User Roles & Access Control Matrix

| Role | Corporate Responsibilities | Permitted Actions |
| :--- | :--- | :--- |
| **Employee** (`ROLE_EMPLOYEE`) | Individual team members | View personal quotas, apply for leave, track request statuses, cancel pending/eligible approved leaves, view company holidays, maintain profile. |
| **Manager** (`ROLE_MANAGER`) | Team and engineering leads | View team pending review queues, review overlapping absence conflict alerts, approve/reject requests with mandatory/optional comments, view team absence calendars. |
| **HR Administrator** (`ROLE_ADMIN`) | People operations and system leadership | Full administrative control: manage employee records, configure reporting hierarchy, tune leave policies, schedule public holidays, manually adjust balances with audit justifications, inspect aggregate reports, stream CSV data exports. |

Server-side authorization is enforced through Spring Security matchers (`hasRole('ADMIN')`, `hasAnyRole('MANAGER', 'ADMIN')`) and `@PreAuthorize` annotations, preventing any client-side privilege escalation or Direct Object Reference (BOLA/IDOR) exploits.

---

## Core Business Modules

```
+-----------------------------------------------------------------------------------+
|                                  LEAVEFLOW CORE                                   |
+-----------------------------------------------------------------------------------+
| [Module A: Authentication & Security]      [Module B: Employee Directory]         |
| - BCrypt Password Hashing                  - Employee Profiles & Hierarchy        |
| - Role-Based URL Route Guards              - Safe Deactivation (Preserves History)|
| - Session Fixation & CSRF Protection       - Personal Profile Updates             |
+-----------------------------------------------------------------------------------+
| [Module C: Policy & Holiday Engine]        [Module D: Request Lifecycle]          |
| - Configurable Quotas & Limits             - Strict PENDING -> APPROVED / REJECT  |
| - Weekend Exclusion Toggles                - Self-Overlap Prevention              |
| - Corporate Public Holiday Exclusions      - Team Absence Conflict Detection      |
+-----------------------------------------------------------------------------------+
| [Module E: Balance & Concurrency Engine]   [Module F: Interactive Calendar]       |
| - PESSIMISTIC_WRITE Balance Row Locking    - Approved Leave & Pending Badges      |
| - Zero Negative Balances Enforced          - Public Holiday Badges                |
| - Automatic Balance Reversal on Cancel     - Departmental Filters                 |
+-----------------------------------------------------------------------------------+
| [Module G: Notification Engine]            [Module H: Reports & CSV Export]       |
| - In-App Unread Alerts                     - Real-Time SQL Aggregate Analytics    |
| - Action-Driven Event Triggers             - RFC 4180 Streaming Request CSV       |
| - Top Navigation Bar Notification Hub      - RFC 4180 Streaming Balance CSV       |
+-----------------------------------------------------------------------------------+
```

---

## System Architecture & Design

```mermaid
graph TD
    subgraph Client Tier
        Browser[Desktop / Mobile Web Browser]
    end

    subgraph Presentation Tier
        Dispatcher[DispatcherServlet]
        WebControllers[Controllers: Auth, LeaveRequest, Manager, Admin, Profile, Calendar]
        ApiControllers[REST Controller: LeaveRequestApiController]
        Thymeleaf[Thymeleaf Engine + Bootstrap 5]
    end

    subgraph Security Layer
        Filter[SecurityFilterChain]
        UDS[CustomUserDetailsService]
        BCrypt[BCryptPasswordEncoder]
    end

    subgraph Service Tier
        LeaveSvc[LeaveService]
        CalcSvc[LeaveCalculationService]
        PolicySvc[LeavePolicyService]
        HolidaySvc[HolidayService]
        UserSvc[UserService]
        ReportSvc[ReportService]
        NotifSvc[NotificationService]
        AuditSvc[AuditService]
    end

    subgraph Persistence Tier
        Repos[Spring Data JPA Repositories]
        LockMgr[Pessimistic Locking Manager]
    end

    subgraph Storage Tier
        MySQL[(MySQL 8.0 InnoDB)]
        Flyway[Flyway Migrations V1, V2, V3]
    end

    Browser -->|HTTPS + CSRF Token| Filter
    Filter --> Dispatcher
    Dispatcher --> WebControllers & ApiControllers
    WebControllers --> Thymeleaf
    Thymeleaf --> Browser
    WebControllers & ApiControllers --> LeaveSvc & UserSvc & ReportSvc & PolicySvc & HolidaySvc
    LeaveSvc --> CalcSvc & NotifSvc & AuditSvc
    CalcSvc --> HolidaySvc
    LeaveSvc & UserSvc & ReportSvc & PolicySvc & HolidaySvc --> Repos
    Repos --> LockMgr --> MySQL
    Flyway -.-> MySQL
```

---

## Database Design (ERD) & Migrations

LeaveFlow uses **Flyway** for automated, reproducible relational schema migrations:
- `V1__init_schema.sql`: Core tables (`users`, `leave_requests`, `leave_balances`).
- `V2__audit_policy_notification.sql`: Enterprise extensions (`leave_policies`, `audit_logs`, `notifications`).
- `V3__leaveflow_major_upgrade.sql`: Upgrades schema with `employee_code`, `department`, `job_title`, `phone`, self-referencing `manager_id`, `holidays` table, and `exclude_holidays` policy columns.

```mermaid
erDiagram
    USERS ||--o{ LEAVE_REQUESTS : "submits"
    USERS ||--o{ LEAVE_REQUESTS : "reviews"
    USERS ||--o{ LEAVE_BALANCES : "owns"
    USERS ||--o{ NOTIFICATIONS : "receives"
    USERS ||--o{ USERS : "manages"
    LEAVE_POLICIES ||--o{ LEAVE_BALANCES : "governs"

    USERS {
        bigint id PK
        varchar employee_code UK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar department
        varchar job_title
        varchar phone
        bigint manager_id FK
        varchar role
        boolean active
    }

    LEAVE_REQUESTS {
        bigint id PK
        bigint employee_id FK
        varchar leave_type
        date start_date
        date end_date
        int days_requested
        varchar status
        bigint reviewed_by FK
        varchar manager_comment
    }

    LEAVE_BALANCES {
        bigint id PK
        bigint user_id FK
        varchar leave_type
        int allocated_days
        int used_days
    }

    LEAVE_POLICIES {
        bigint id PK
        varchar leave_type UK
        int default_allocation
        boolean exclude_weekends
        boolean exclude_holidays
        int max_consecutive_days
    }

    HOLIDAYS {
        bigint id PK
        varchar name
        date holiday_date UK
        boolean optional_holiday
        boolean active
    }
```

---

## Leave Request State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING: Employee Submits Request
    
    state PENDING {
        [*] --> InReview: Pre-checks Passed & Overlap Cleared
    }

    PENDING --> APPROVED: Manager Approves (Pessimistic Balance Deducted)
    PENDING --> REJECTED: Manager Rejects (Balance Unchanged)
    PENDING --> CANCELLED: Employee Cancels (Pending Balance Released)
    
    APPROVED --> CANCELLED: Employee Cancels Future Leave (Balance Automatically Refunded)
    
    APPROVED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

---

## Advanced Engineering Features

### Deterministic Working-Day Engine with Public Holiday Exclusion
The engine calculates actual business days between two dates dynamically:
$$\text{Days} = \sum_{d = \text{StartDate}}^{\text{EndDate}} \mathbb{I}(d)$$
Where non-working days (Saturdays, Sundays, and dates matching active corporate public holidays in the `holidays` table) are selectively excluded based on active leave policy rules.

### Pessimistic Concurrency Locking on Balances
To prevent double-deduction race conditions when multiple managers review requests simultaneously, `LeaveService.reviewRequest` acquires a database-level write lock:
```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT lb FROM LeaveBalance lb WHERE lb.user.id = :userId AND lb.leaveType = :leaveType")
Optional<LeaveBalance> findWithLockByUserIdAndLeaveType(@Param("userId") Long userId, @Param("leaveType") LeaveType leaveType);
```
Under MySQL InnoDB, this issues `SELECT ... FOR UPDATE`, ensuring serial execution of balance deductions inside the transaction boundary.

### Managerial Team Conflict Warning Alerts
When a manager opens a pending leave request, the system runs `findDepartmentAbsenceConflicts(...)` and highlights any overlapping approved absences for colleagues within the same department:
> ⚠️ **Team Coverage Alert:** Sarah Connor (Senior Software Engineer) also has approved leave (10/24 - 10/28) during these requested dates. Ensure department coverage before approving.

### Operational Reports & RFC 4180 Streaming CSV Exports
HR administrators have real-time visibility into workforce metrics powered by indexed SQL aggregations:
- Status summaries, department consumption, leave category distribution, and monthly absence trends.
- Streaming CSV downloads: `/admin/reports/export/requests.csv` and `/admin/reports/export/balances.csv` utilize `ResponseEntity<InputStreamResource>` to stream data directly without memory buffering.

---

## Technology Stack

- **Language & Runtime:** Java 17 (LTS)
- **Framework:** Spring Boot 3.3.4
- **Security:** Spring Security 6.3 (BCrypt, Session Fixation Protection, CSRF)
- **Persistence & ORM:** Spring Data JPA, Hibernate 6.5.3
- **Database Engine:** MySQL 8.0+ (Production), H2 (Local dev & In-memory testing)
- **Database Migrations:** Flyway 10.x
- **Templating & UI:** Thymeleaf 3.1, HTML5, CSS3, JavaScript (ES6), Bootstrap 5.3.3
- **Testing Frameworks:** JUnit 5, Mockito 5, Spring Security Test, AssertJ
- **Build & DevOps:** Apache Maven 3.9+ (with Maven Wrapper `./mvnw`), Docker, Docker Compose

---

## Local Development & Setup Guide

### 1. Prerequisites
- **JDK 17+** installed and configured (`java -version`)
- **MySQL 8.0+** running locally on port 3306 *(optional if using the built-in `local` H2 profile)*

### 2. Quick Start (Zero-Setup In-Memory H2 Profile)
Run immediately without configuring MySQL:
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```
*(On Windows PowerShell/CMD, use `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"`.)*

### 3. Configure MySQL Database (Production-like Local Run)
Create the MySQL database:
```sql
CREATE DATABASE leaveflow_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Copy `.env.example` or export environment variables (or update `src/main/resources/application.properties`):
```properties
SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/leaveflow_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
SPRING_DATASOURCE_USERNAME=root
SPRING_DATASOURCE_PASSWORD=your_password
SPRING_FLYWAY_ENABLED=true
```

Flyway will automatically execute database migrations (`V1`, `V2`, `V3`) on startup when enabled.

### 4. Build & Verify Tests
```bash
# Build and verify all unit & integration tests
./mvnw clean test

# Start the Spring Boot application
./mvnw spring-boot:run
```
The application will be accessible at: `http://localhost:8080`

---

## Docker & Containerized Deployment

To launch the complete application along with a dedicated MySQL 8 container in one command:
```bash
docker compose up --build
```
This spins up:
- `mysql`: MySQL 8.0 server on port 3306 with health check verification.
- `app`: Spring Boot container on port 8080 with automated health checks and restart policies.

---

## Automated Verification & Test Matrix

The test suite covers unit business logic, multi-table transactions, pessimistic concurrency locks, and security access boundaries.

### Actual Verified Test Results:
```
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Tests run: 82, Failures: 0, Errors: 0, Skipped: 0
[INFO] ------------------------------------------------------------------------
```

| Suite | Category | Tests | Description |
| :--- | :--- | :--- | :--- |
| `LeaveCalculationServiceTest` | Unit | 9 | Working-day calculations, weekend exclusions, statutory holiday exclusions. |
| `LeaveServiceTest` | Unit | 14 | Lifecycle state machine, self-overlap checks, insufficient balance blocks, cancellation reversals. |
| `LeavePolicyServiceTest` | Unit | 5 | Policy configuration changes and allocation limits. |
| `HolidayServiceTest` | Unit | 5 | Holiday creation, duplicate validation, date range lookups. |
| `NotificationServiceTest` | Unit | 6 | In-app alerts, unread counters, mark-as-read transitions. |
| `ReportServiceTest` | Unit | 4 | Real database aggregations and CSV byte streaming. |
| `UserServiceTest` | Unit | 3 | Password encoding, profile updates, balance queries. |
| `LeaveWorkflowIntegrationTest`| Integration | 11 | End-to-end user workflows, database transactions, balance restoration. |
| `AdminControllerIntegrationTest`| Integration | 10 | HR dashboard, employee registration, deactivations, balance adjustments, CSV exports, 403 Forbidden. |
| `ProfileControllerIntegrationTest`| Integration | 2 | Profile inspection with manager associations and profile updates. |
| `LeaveRequestApiControllerIntegrationTest` | Integration | 5 | REST API endpoints, JSON serialization, review status updates. |
| `AuthControllerIntegrationTest` | Integration | 8 | Authentication redirects, CSRF checks, role-based access control. |
| **Total** | **All** | **82** | **100% Pass Rate Across All Suites** |

---

## Demo Scenario & Seed Credentials

When starting with an empty database, `DataInitializer` seeds ready-to-test corporate accounts:

| Role | Persona Name | Email | Password | Department | Initial Entitlements |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **HR Administrator** | Eleanor Vance | `admin@leaveflow.com` | `password123` | Human Resources | Full Administrative Access |
| **Team Manager** | Alex Vance | `manager@leaveflow.com` | `password123` | Engineering | Lead Reviewer (25 Annual) |
| **Senior Engineer** | Sarah Connor | `employee@leaveflow.com` | `password123` | Engineering | Reports to Alex (20 Annual, 10 Sick, 5 Casual) |
| **Software Engineer** | John Doe | `john.doe@leaveflow.com` | `password123` | Engineering | Reports to Alex (20 Annual, 10 Sick, 5 Casual) |
| **Marketing Manager** | Emily Davis | `emily.davis@leaveflow.com`| `password123` | Marketing | Reports to Eleanor (20 Annual, 10 Sick, 5 Casual) |

### Step-by-Step Demonstration Flow:
1. **Submit Request:** Log in as `employee@leaveflow.com` and submit a 3-day Annual Leave request. Notice how weekends and configured public holidays are not deducted from available quotas.
2. **Review Conflict Alert:** Log in as `manager@leaveflow.com` and navigate to the Manager Dashboard. Open Sarah's request to see the team absence conflict alert banner.
3. **Approve Request:** Approve the request with a decision comment. Notice the instant database balance deduction backed by pessimistic locking.
4. **Inspect Calendar:** Open the Calendar to view the approved absence highlighted alongside scheduled company public holidays.
5. **Manage HR Governance:** Log in as `admin@leaveflow.com`. View the organization-wide metrics, adjust employee balances, register a new employee, configure holiday dates, and download the streaming CSV reports.

---

## Complete Route & Security Matrix

### Web Application Endpoints
| HTTP Method | Route | Authorized Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/login` | Public | Secure login form |
| `GET` | `/employee/dashboard` | `ROLE_EMPLOYEE` | Employee personal quotas & request history |
| `GET` | `/leave-requests/new` | `ROLE_EMPLOYEE` | Leave application form |
| `POST`| `/leave-requests` | `ROLE_EMPLOYEE` | Submit new leave application |
| `GET` | `/leave-requests/{id}` | Authenticated | View request timeline & details |
| `POST`| `/leave-requests/{id}/cancel` | Authenticated | Cancel pending or future approved leave |
| `GET` | `/manager/dashboard` | `ROLE_MANAGER`, `ROLE_ADMIN` | Manager team pending review queue |
| `GET` | `/manager/requests` | `ROLE_MANAGER`, `ROLE_ADMIN` | Multi-criteria paginated search |
| `GET` | `/manager/requests/{id}/review` | `ROLE_MANAGER`, `ROLE_ADMIN` | Review request with conflict detection |
| `POST`| `/manager/requests/{id}/approve`| `ROLE_MANAGER`, `ROLE_ADMIN` | Approve request with balance deduction |
| `POST`| `/manager/requests/{id}/reject` | `ROLE_MANAGER`, `ROLE_ADMIN` | Reject request with comment |
| `GET` | `/admin/dashboard` | `ROLE_ADMIN` | HR Admin executive summary dashboard |
| `GET` | `/admin/employees` | `ROLE_ADMIN` | Paginated employee directory & search |
| `POST`| `/admin/employees` | `ROLE_ADMIN` | Register employee with auto-balances |
| `POST`| `/admin/employees/{id}/toggle-status`| `ROLE_ADMIN` | Deactivate/activate employee |
| `GET` | `/admin/employees/{id}/balances` | `ROLE_ADMIN` | View & adjust employee balances |
| `GET` | `/admin/holidays` | `ROLE_ADMIN` | Manage corporate public holidays |
| `GET` | `/admin/reports` | `ROLE_ADMIN` | Aggregate analytics charts |
| `GET` | `/admin/reports/export/requests.csv` | `ROLE_ADMIN` | Stream leave requests CSV |
| `GET` | `/admin/reports/export/balances.csv` | `ROLE_ADMIN` | Stream employee balances CSV |
| `GET` | `/calendar` | Authenticated | Company absence & holiday calendar |
| `GET` | `/profile` | Authenticated | View & update user profile |
| `GET` | `/notifications` | Authenticated | Notification hub |

### REST API Endpoints (HTTP Basic)
| HTTP Method | Route | Authorized Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/leave-requests/my` | Authenticated | Paginated personal leave requests |
| `POST`| `/api/v1/leave-requests` | Authenticated | Submit leave request via JSON |
| `GET` | `/api/v1/leave-requests/{id}` | Authenticated | Request details (ownership verified) |
| `POST`| `/api/v1/leave-requests/{id}/cancel` | Authenticated | Cancel leave request |
| `GET` | `/api/v1/leave-requests/pending` | `ROLE_MANAGER`, `ROLE_ADMIN` | View pending approval queue |
| `POST`| `/api/v1/leave-requests/{id}/review` | `ROLE_MANAGER`, `ROLE_ADMIN` | Review request with JSON action |
| `GET` | `/api/v1/balances/my` | Authenticated | Current leave balance quotas |

---

## License

This project is open-source and released under the [MIT License](LICENSE).
