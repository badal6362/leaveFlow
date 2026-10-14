# LeaveFlow &mdash; Employee Leave Management System

A robust, enterprise-grade leave management web application built with **Java 17/21**, **Spring Boot 3.3**, **Spring Security 6**, **Spring Data JPA / Hibernate**, and **Thymeleaf with Bootstrap 5**.

Designed and crafted as a production-quality portfolio project demonstrating solid software engineering principles, clean MVC architecture, transactional integrity, concurrency-safe balance updates, role-based access control (RBAC), and automated testing.

---

## Table of Contents

1. [Project Overview](#project-overview)
2. [Key Features](#key-features)
3. [Technology Stack](#technology-stack)
4. [System Architecture](#system-architecture)
5. [Database Design & ERD](#database-design--erd)
6. [Business Rules & Domain Logic](#business-rules--domain-logic)
7. [Getting Started & Installation](#getting-started--installation)
8. [Configuration & Environment Variables](#configuration--environment-variables)
9. [Running the Application](#running-the-application)
10. [Automated Test Suite](#automated-test-suite)
11. [Demo Accounts](#demo-accounts)
12. [Main Routes & Access Matrix](#main-routes--access-matrix)
13. [Interview Study Guide (Capgemini Exceller)](#interview-study-guide-capgemini-exceller)
14. [Limitations & Future Roadmap](#limitations--future-roadmap)

---

## Project Overview

Managing employee time off requires strict accuracy, auditability, and protection against concurrency issues such as double approvals or race conditions. **LeaveFlow** models an authentic internal corporate leave workflow where employees track their leave allowances and submit time-off requests, while managers review, approve, or reject those requests with transactional certainty.

### Core Objectives Delivered:
- **No In-Memory Shortcuts:** All business rules execute against transactional database queries.
- **Strict Role Boundaries:** Clear separation between `ROLE_EMPLOYEE` and `ROLE_MANAGER`.
- **Concurrency & Overlap Protection:** Overlapping request rejection and pessimistic write-locking during leave approvals.
- **Modern Responsive UI:** Polished interface using Bootstrap 5, responsive data tables, live calculation helpers, and feedback alerts.

---

## Key Features

### For Employees (`ROLE_EMPLOYEE`)
- **Personalized Dashboard:** Live overview of allocated, used, and remaining days for Annual, Sick, Casual, and Unpaid leave with progress bars.
- **Leave Application Form:**
  - Select from standardized leave types with clear descriptions.
  - Interactive client-side duration helper + strict server-side validation.
  - Server validation ensuring start date is not after end date.
  - Automatic clash detection preventing overlapping active requests.
- **Request History:** Chronological history of all personal leave requests with colored status pills (`PENDING`, `APPROVED`, `REJECTED`).
- **Detailed Request View:** Deep-dive into each request with full timeline, submitted timestamp, reviewed timestamp, and manager remarks.

### For Managers (`ROLE_MANAGER`)
- **Review Dashboard:** Comprehensive queue of pending leave requests requiring review.
- **Contextual Decision Support:** Visual indicators displaying the employee's current available balance before taking action.
- **Focused Review Screen:** Full view of the employee's leave reason, date span, and real-time balance breakdown.
- **Transactional Approval & Rejection:**
  - Approval transactionally deducts requested days from the employee's balance with pessimistic locking.
  - Rejection marks the request as rejected without altering leave balances.
  - Optional manager feedback comment recorded on the request audit record.

---

## Technology Stack

| Layer | Technologies Used |
|---|---|
| **Backend Language** | Java 17 (LTS) / Java 21 compatible |
| **Framework** | Spring Boot 3.3.4 |
| **Security** | Spring Security 6 (BCrypt Password Hashing, CSRF Protection, RBAC) |
| **Persistence / ORM** | Spring Data JPA, Hibernate 6.5 |
| **Database** | MySQL 8.0 (Production) / Embedded H2 (Local Development & Integration Tests) |
| **Schema Migrations** | Flyway (`V1__init_schema.sql`) |
| **Server-Side Rendering** | Thymeleaf 3 + Thymeleaf Extras Spring Security 6 |
| **Frontend Styling** | Bootstrap 5.3.3, Bootstrap Icons, Custom CSS |
| **Testing** | JUnit 5, Mockito, Spring Boot Test, Spring Security Test, MockMvc |
| **Build & Packaging** | Apache Maven 3.9 & Maven Wrapper (`mvnw`) |

---

## System Architecture

LeaveFlow adopts a clean, modular monolith architecture with strict separation of concerns:

```mermaid
graph TD
    User([Browser Client]) -->|HTTP Requests with CSRF| FilterChain[Spring Security Filter Chain]
    FilterChain -->|Authentication & Authorization| Dispatcher[Spring MVC DispatcherServlet]
    
    subgraph Controller Layer
        AuthController[AuthController]
        EmpController[EmployeeController]
        ReqController[LeaveRequestController]
        MgrController[ManagerController]
    end

    Dispatcher --> AuthController
    Dispatcher --> EmpController
    Dispatcher --> ReqController
    Dispatcher --> MgrController

    subgraph Service Layer (Business Logic & Transactions)
        LeaveService[LeaveService\n@Transactional]
        CalcService[LeaveCalculationService]
        UserService[UserService]
    end

    ReqController --> LeaveService
    MgrController --> LeaveService
    EmpController --> LeaveService
    LeaveService --> CalcService
    LeaveService --> UserService

    subgraph Repository Layer
        UserRepo[UserRepository]
        BalRepo[LeaveBalanceRepository\nPessimistic Lock]
        ReqRepo[LeaveRequestRepository]
    end

    LeaveService --> UserRepo
    LeaveService --> BalRepo
    LeaveService --> ReqRepo

    subgraph Database
        DB[(MySQL 8.0 / H2)]
    end

    UserRepo --> DB
    BalRepo --> DB
    ReqRepo --> DB
```

---

## Database Design & ERD

```mermaid
erDiagram
    USERS ||--o{ LEAVE_BALANCES : owns
    USERS ||--o{ LEAVE_REQUESTS : submits
    USERS ||--o{ LEAVE_REQUESTS : reviews

    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar role
        boolean active
        timestamp created_at
    }

    LEAVE_BALANCES {
        bigint id PK
        bigint user_id FK
        varchar leave_type
        int allocated_days
        int used_days
    }

    LEAVE_REQUESTS {
        bigint id PK
        bigint employee_id FK
        bigint reviewed_by FK
        varchar leave_type
        date start_date
        date end_date
        int days_requested
        varchar reason
        varchar status
        varchar manager_comment
        timestamp created_at
        timestamp reviewed_at
    }
```

### Constraints & Indexes
1. **`users.email`**: Unique constraint (`uk_users_email`).
2. **`leave_balances(user_id, leave_type)`**: Unique composite constraint (`uk_user_leave_type`).
3. **`chk_used_allocated_days`**: Database check constraint ensuring `used_days <= allocated_days`.
4. **`idx_leave_request_employee`**: Index on `leave_requests.employee_id` for fast history retrieval.
5. **`idx_leave_request_status`**: Index on `leave_requests.status` for the manager queue.
6. **`idx_leave_request_dates`**: Composite index on `(start_date, end_date)` for fast overlap verification.

---

## Business Rules & Domain Logic

1. **Inclusive Calendar Days Policy:** Under version 1, leave duration is calculated inclusively as `ChronoUnit.DAYS.between(startDate, endDate) + 1` calendar days (e.g. Friday to Monday = 4 days).
2. **Date Ordering Validation:** The server strictly checks `!startDate.isAfter(endDate)`. Forms submitted with invalid dates are rejected with meaningful feedback.
3. **Overlap Prohibition:** Employees cannot submit a request that overlaps with any of their existing `PENDING` or `APPROVED` requests. Overlaps are detected via:
   `r.startDate <= :newEndDate AND r.endDate >= :newStartDate`.
4. **Zero-Balance Prevention:** Employees with 0 remaining days for a leave category cannot submit new requests for that type.
5. **Two-Stage Balance Reservation:**
   - Submitting a request creates a `PENDING` record (balance remains available).
   - Approving a request re-checks available balance and locks the balance record using a **pessimistic write lock** (`SELECT ... FOR UPDATE`).
   - `usedDays` is increased by `daysRequested`.
6. **State Machine Finality:** Only `PENDING` requests can transition to `APPROVED` or `REJECTED`. Re-submitting an approval or rejection on an already reviewed request is rejected.
7. **Zero-Consumption on Rejection:** Rejected requests do not alter leave balances.
8. **Strict Ownership Check:** Employees can view only their own requests. Attempting to view another employee's request produces an HTTP 403 Access Denied error.

---

## Getting Started & Installation

### Prerequisites
- **Java Development Kit:** JDK 17 (or JDK 21)
- **Build Tool:** Apache Maven 3.9+ (or included Maven Wrapper `./mvnw`)
- **Database (Optional for local dev):** MySQL 8.0 (embedded H2 is included out-of-the-box)

### Clone & Build
```bash
git clone https://github.com/your-username/leaveflow.git
cd leaveflow

# Build and execute all unit and integration tests
./mvnw clean test

# Package executable JAR
./mvnw clean package
```

---

## Configuration & Environment Variables

LeaveFlow supports zero-setup embedded H2 for instant evaluation, as well as full production MySQL 8.0 connectivity.

### Environment Variables

| Variable | Default Value | Description |
|---|---|---|
| `SERVER_PORT` | `8080` | Port for the HTTP server |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/leaveflow_db...` | MySQL JDBC Connection URL |
| `SPRING_DATASOURCE_USERNAME` | `root` | MySQL Database Username |
| `SPRING_DATASOURCE_PASSWORD` | `""` (empty) | MySQL Database Password |
| `SPRING_JPA_DDL_AUTO` | `update` | Hibernate DDL generation mode |
| `SPRING_FLYWAY_ENABLED` | `false` | Enable/disable Flyway migrations |

---

## Running the Application

### Option A: Instant Local Mode (Embedded H2 & Seed Data)
Zero database setup required. Runs with full in-memory persistence and automatic sample data:
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```
Or execute the packaged JAR:
```bash
java -jar target/leaveflow-1.0.0.jar --spring.profiles.active=local
```
Open your browser at **http://localhost:8080**.

### Option B: Production MySQL 8.0 Mode
1. Create the database in MySQL:
   ```sql
   CREATE DATABASE leaveflow_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
2. Start the application:
   ```bash
   java -jar target/leaveflow-1.0.0.jar \
     --SPRING_DATASOURCE_URL="jdbc:mysql://localhost:3306/leaveflow_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC" \
     --SPRING_DATASOURCE_USERNAME=root \
     --SPRING_DATASOURCE_PASSWORD=your_password
   ```

---

## Automated Test Suite

Testing is implemented across multiple layers with **30 automated tests**:

```bash
./mvnw test
```

### Test Summary:
- **`LeaveCalculationServiceTest` (5 tests):**
  - Same-day duration calculation (1 day).
  - Multi-day calendar calculation.
  - Weekend inclusion check.
  - Negative duration exception when start date > end date.
  - Null date validation checks.
- **`LeaveServiceTest` (8 unit tests with Mockito):**
  - Valid request creation and initial `PENDING` status.
  - Overlapping request rejection.
  - Zero-balance request rejection.
  - Transactional approval with balance deduction.
  - Approval failure on insufficient balance.
  - Duplicate review rejection (state machine transition rules).
  - Rejection without balance deduction.
  - Cross-user ownership authorization.
- **`UserServiceTest` (3 tests):**
  - User lookup by email.
  - Missing user exception handling.
  - BCrypt password encoding & default balance initialization (Annual, Sick, Casual, Unpaid).
- **`AuthControllerIntegrationTest` (8 tests with MockMvc):**
  - Public login accessibility.
  - Unauthenticated redirect handling.
  - Employee dashboard role restriction.
  - Manager dashboard role protection (403 for employees).
  - Manager access confirmation.
  - CSRF protection rejection on unauthenticated state changes.
  - Secure logout flow with session invalidation.
- **`LeaveWorkflowIntegrationTest` (6 end-to-end tests):**
  - Full leave application submission with flash redirection.
  - Server validation on invalid date ranges.
  - Manager approval flow with live balance deduction verification.
  - Manager rejection flow with verified balance preservation.
  - Role-based prevention of employees approving requests.
  - Cross-employee detail view denial (403 Forbidden).

---

## Demo Accounts

Pre-seeded accounts are provided for immediate evaluation (passwords are securely hashed with BCrypt):

| Name | Role | Email | Password | Pre-seeded Leave Balance |
|---|---|---|---|---|
| **Sarah Connor** | `ROLE_EMPLOYEE` | `employee@leaveflow.com` | `password123` | 18 Annual, 9 Sick, 5 Casual, 30 Unpaid |
| **John Doe** | `ROLE_EMPLOYEE` | `john.doe@leaveflow.com` | `password123` | 20 Annual, 10 Sick, 5 Casual, 30 Unpaid |
| **Alex Vance** | `ROLE_MANAGER` | `manager@leaveflow.com` | `password123` | N/A (Manager / Reviewer) |

*The login page includes convenient one-click demo credential buttons to pre-fill login inputs.*

---

## Main Routes & Access Matrix

| Route | Method | Permitted Role | Purpose |
|---|---|---|---|
| `/login` | `GET`, `POST` | Public | Authentication entry point |
| `/logout` | `POST` | Authenticated | CSRF-secured sign out |
| `/dashboard-redirect` | `GET` | Authenticated | Directs users to their role-specific dashboard |
| `/employee/dashboard` | `GET` | `ROLE_EMPLOYEE` | View balances and personal request history |
| `/leave-requests/new` | `GET` | `ROLE_EMPLOYEE` | Render new leave request form |
| `/leave-requests` | `POST` | `ROLE_EMPLOYEE` | Submit leave request with validation |
| `/leave-requests/{id}` | `GET` | Owner or Manager | View details of a specific request |
| `/manager/dashboard` | `GET` | `ROLE_MANAGER` | View queue of pending requests |
| `/manager/requests/{id}/review` | `GET` | `ROLE_MANAGER` | Focused review page with employee balance summary |
| `/manager/requests/{id}/approve` | `POST` | `ROLE_MANAGER` | Transactionally approve request & deduct days |
| `/manager/requests/{id}/reject` | `POST` | `ROLE_MANAGER` | Reject request without balance deduction |
| `/access-denied` | `GET` | Public / Auth | Friendly 403 Forbidden error page |

---

## Interview Study Guide (Capgemini Exceller)

Prepare to discuss these key architectural and technical decisions:

1. **How does LeaveFlow protect against concurrent double-approvals?**
   - Implements `@Transactional` on service methods.
   - Uses **Pessimistic Locking** (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) on `LeaveBalance` records (`SELECT ... FOR UPDATE`).
   - Checks the request state: only `PENDING` records are allowed to transition.
2. **Why use dedicated DTOs instead of binding JPA Entities directly?**
   - Prevents **Mass Assignment vulnerabilities** (e.g. an attacker injecting `status=APPROVED` or modifying `employee_id` in form POST data).
   - Keeps HTTP presentation separate from database mapping.
3. **How does Spring Security enforce Role-Based Access Control (RBAC)?**
   - Configured via `SecurityFilterChain` with `hasRole('EMPLOYEE')` and `hasRole('MANAGER')`.
   - Method-level or service-level ownership checks ensure that employees can only read their own leave requests.
4. **Why is Post/Redirect/Get (PRG) pattern important?**
   - Prevents duplicate form submissions when a user refreshes the page or uses the browser back button.
   - Utilizes `RedirectAttributes.addFlashAttribute` to safely convey success/error messages across redirects.
5. **How are passwords stored securely?**
   - Uses `BCryptPasswordEncoder` with a salted, work-factor-based hash. Plaintext passwords are never stored or logged.

---

## Limitations & Future Roadmap

- **Working Days vs. Calendar Days:** Version 1 counts inclusive calendar days. Version 2 can integrate an organizational holiday calendar and exclude weekends automatically.
- **Half-Day Leave Support:** Currently supports full-day granularity. Future releases can introduce a decimal or `HalfDayPeriod` (FIRST_HALF, SECOND_HALF).
- **Email Notifications:** Asynchronous event listeners (`@Async`, `ApplicationEventPublisher`) to dispatch email alerts on submission, approval, or rejection.
- **Document Attachments:** Allowing medical certificate uploads (PDF/images) for sick leave requests.

---

&copy; 2026 **LeaveFlow** &bull; Designed and Built with Spring Boot 3 &amp; Thymeleaf.
