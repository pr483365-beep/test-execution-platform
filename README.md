# Test Execution & Automation Management Platform

A microservices-based backend platform designed to manage software testing activities, test execution lifecycles, execution results, automated report generation, and email notifications.

The platform demonstrates practical backend engineering concepts, including distributed service communication, event-driven architecture, asynchronous processing, database consistency, concurrency control, fault tolerance, and automated testing.

## Technology Stack

| Category | Technologies |
|---|---|
| Programming Language | Java 17 |
| Backend Framework | Spring Boot 4 |
| Persistence | Spring Data JPA, Hibernate |
| Database | MySQL |
| Service Communication | REST APIs, Spring Cloud OpenFeign |
| Event Streaming | Apache Kafka |
| Object Storage | AWS S3 SDK, MinIO |
| PDF Generation | OpenPDF |
| Data Visualization | JFreeChart |
| Email Notifications | Spring Mail, SMTP |
| Testing | JUnit 5, Mockito, Embedded Kafka |
| Infrastructure | Docker, Docker Compose |
| Build Tool | Maven |
| Version Control | Git, GitHub |
| API Testing | Postman |

## System Architecture

The application follows a microservices architecture with independent service responsibilities and database-per-service design.

```mermaid
flowchart TD
    Client[REST API Client]
    PS[Project Service]
    ES[Execution Service]
    RS[Reporting Service]
    NS[Notification Service]
    US[User Service]
    K[Apache Kafka]
    S3[MinIO / S3 Storage]
    SMTP[SMTP Email Server]

    Client --> PS
    Client --> ES
    Client --> RS
    Client --> US

    ES -->|OpenFeign| PS
    ES -->|OpenFeign| US
    ES -->|Execution Events| K

    K -->|execution-completed| RS
    K -->|execution-started| NS

    RS -->|OpenFeign| ES
    RS --> S3
    RS -->|report-generated| K

    K -->|report-generated| NS
    NS -->|Execution Details| ES
    NS -->|Recipient Details| US
    NS -->|PDF Download| RS
    NS --> SMTP

    PS --> PDB[(project_db)]
    ES --> EDB[(execution_db)]
    RS --> RDB[(reporting_db)]
    NS --> NDB[(notification_db)]
    US --> UDB[(user_db)]
```

## Microservices

| Microservice | Port | Database |
|---|---|---|
| Project Service | 8081 | project_db |
| Execution Service | 8082 | execution_db |
| Reporting Service | 8083 | reporting_db |
| User Service | 8084 | user_db |
| Notification Service | 8085 | notification_db |

### 1. Project Service

Responsible for managing testing resources and project organization.

Features:

- Project creation, retrieval, modification, and deletion.
- Project lifecycle management.
- Test suite management.
- Test case and test step management.
- Project member management.
- Project member role assignment.
- Duplicate project and member validation.
- Resource dependency validation before deletion.
- Centralized exception handling.

### 2. Execution Service

Responsible for managing the complete test execution lifecycle.

Features:

- Start executions using project, test suite, or selected test cases.
- Create independent snapshots of test cases and test steps.
- Preserve historical execution data when original test cases are modified.
- Update individual test step execution results.
- Derive test case results from step-level outcomes.
- Calculate execution-level result statistics.
- Complete or abort test executions.
- Reopen test cases for corrections.
- Execution revision management.
- Transactional consistency and pessimistic locking.
- Publish execution lifecycle events through Apache Kafka.

### 3. Reporting Service

Responsible for asynchronous report generation, storage, and retrieval.

Features:

- Automatic summary report generation after execution completion.
- Manual summary and detailed report generation.
- PDF generation using OpenPDF.
- Graphical execution statistics using JFreeChart.
- Execution revision-based report versioning.
- Duplicate report prevention and existing report reuse.
- Asynchronous report processing using configurable thread pools.
- Atomic report claiming using unique ownership tokens.
- Lease-based worker ownership and heartbeat renewal.
- Recovery of expired report generation tasks.
- Automatic retries with exponential backoff.
- Transient and permanent failure classification.
- AWS S3-compatible object storage using MinIO.
- Streaming PDF download APIs.
- Kafka-based report generation events.

### 4. User Service

Responsible for maintaining user information.

Features:

- User registration and management.
- Unique email validation.
- User information retrieval through REST APIs.
- User information integration with execution and notification services.

### 5. Notification Service

Responsible for execution lifecycle email notifications.

Features:

- Execution-started email notifications.
- Execution-completed email with summary PDF attachment.
- Database-driven HTML email templates.
- Dynamic placeholder substitution.
- HTML escaping and email subject validation.
- Recipient validation.
- PDF attachment size and content-type validation.
- Notification history tracking.
- Duplicate notification suppression for recorded deliveries.
- Kafka consumer retry handling.
- Dead-letter topic integration.

The execution completion notification workflow is currently undergoing integration and end-to-end testing.

## Execution Lifecycle

```mermaid
stateDiagram-v2
    [*] --> IN_PROGRESS
    IN_PROGRESS --> PASSED
    IN_PROGRESS --> FAILED
    IN_PROGRESS --> COMPLETED_WITH_ISSUES
    IN_PROGRESS --> ABORTED
```

Execution results are calculated based on individual test case and test step outcomes.

Test case snapshots preserve the original testing information throughout the execution lifecycle.

## Event-Driven Workflow

The platform uses Apache Kafka to decouple execution, reporting, and notification responsibilities.

```mermaid
sequenceDiagram
    participant C as API Client
    participant E as Execution Service
    participant K as Apache Kafka
    participant R as Reporting Service
    participant S as MinIO Storage
    participant N as Notification Service

    C->>E: Start execution
    E->>K: execution-started
    K->>N: Execution started event
    N->>N: Send started email

    C->>E: Update execution results
    C->>E: Complete execution
    E->>K: execution-completed
    K->>R: Execution completed event

    R->>R: Register and claim report
    R->>E: Retrieve execution data
    R->>R: Generate summary PDF
    R->>S: Upload PDF
    R->>R: Commit generated report status
    R->>K: report-generated

    K->>N: Report generated event
    N->>E: Retrieve execution details
    N->>R: Download PDF
    N->>N: Send completion email with PDF
    N->>N: Record notification history
```

### Kafka Topics

| Topic | Purpose |
|---|---|
| execution-started | Triggers execution-started notifications |
| execution-completed | Triggers automatic summary report generation |
| report-generated | Triggers execution completion notification |
| execution-completed.DLT | Stores failed execution completion events |
| report-generated.DLT | Stores failed report notification events |

Application events and after-commit transaction listeners are used in the report publication workflow to prevent publishing report completion events before the database transaction commits.

## Report Generation Lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> GENERATING: Worker claims report
    GENERATING --> GENERATED: PDF stored successfully
    GENERATING --> PENDING: Retry or lease recovery
    GENERATING --> FAILED: Permanent failure or retries exhausted
    FAILED --> PENDING: Manual retry
```

### Report Types

| Report Type | Description |
|---|---|
| SUMMARY | Execution metadata, result statistics, and graphical summary |
| DETAILED | Execution summary with individual test case results |

### Report Generation Modes

- AUTOMATIC — Triggered by eligible execution completion events.
- MANUAL — Requested through REST APIs.

Generated reports are stored in private S3-compatible object storage and retrieved through the reporting service.

## Reliability and Concurrency

The platform implements several backend reliability mechanisms.

| Mechanism | Purpose |
|---|---|
| Pessimistic Locking | Prevents conflicting execution updates |
| Database Transactions | Maintains consistency across related database operations |
| Unique Constraints | Prevents duplicate report registration |
| Claim Tokens | Identifies the worker responsible for report generation |
| Lease Expiration | Allows abandoned generation tasks to be recovered |
| Heartbeat Renewal | Extends ownership during active report generation |
| Exponential Backoff | Reduces repeated pressure on temporarily unavailable services |
| Failure Classification | Distinguishes retryable and non-retryable failures |
| Bounded Thread Pools | Controls concurrent report generation and download workloads |
| Dead-Letter Topics | Isolates events that cannot be processed successfully |
| Notification History | Suppresses repeated notifications after successful delivery is recorded |

## Database Architecture

Each microservice maintains its own MySQL database.

Services communicate through REST APIs and Kafka events rather than directly accessing another service's database.

| Database | Primary Responsibilities |
|---|---|
| project_db | Projects, suites, cases, steps, and project members |
| execution_db | Execution records, case results, and step results |
| reporting_db | Report metadata, generation status, retry and ownership information |
| user_db | User information |
| notification_db | Email templates and sent notification history |

## Selected REST APIs

### Project Service

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/projects | Create a project |
| GET | /api/projects | Retrieve projects |
| GET | /api/projects/{projectId} | Retrieve project details |
| PUT | /api/projects/{projectId} | Update project |
| DELETE | /api/projects/{projectId} | Delete project |
| PATCH | /api/projects/{projectId}/status | Update project status |
| POST | /api/projects/{projectId}/members | Add project member |
| GET | /api/projects/{projectId}/members | Retrieve project members |

### Reporting Service

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/reports/executions/{executionId} | Request report generation |
| GET | /api/reports/{reportId} | Retrieve report metadata |
| GET | /api/reports/executions/{executionId} | Retrieve execution reports |
| GET | /api/reports/{reportId}/download | Download generated PDF |

## Project Structure

```text
test-execution-platform/
├── project-service/
├── execution-service/
├── reporting-service/
├── user-service/
├── notification-service/
├── pom.xml
└── README.md
```

The project uses a Maven multi-module structure, with individual Spring Boot applications for each microservice.

## Local Development Setup

### Prerequisites

- Java 17
- Maven
- MySQL
- Docker and Docker Compose
- Git
- IntelliJ IDEA or another Java IDE
- SMTP account for email notifications

### 1. Clone the Repository

```bash
git clone https://github.com/pr483365-beep/test-execution-platform.git
cd test-execution-platform
```

### 2. Create MySQL Databases

```sql
CREATE DATABASE IF NOT EXISTS project_db;
CREATE DATABASE IF NOT EXISTS execution_db;
CREATE DATABASE IF NOT EXISTS reporting_db;
CREATE DATABASE IF NOT EXISTS user_db;
CREATE DATABASE IF NOT EXISTS notification_db;
```

### 3. Configure Environment Variables

Configure the required environment variables before starting the services.

| Variable | Purpose |
|---|---|
| DB_USERNAME | MySQL username |
| DB_PASSWORD | MySQL password |
| MINIO_ROOT_USER | MinIO username |
| MINIO_ROOT_PASSWORD | MinIO password |
| MAIL_USERNAME | SMTP account username |
| MAIL_PASSWORD | SMTP account password or app password |

Actual credentials must not be committed to version control.

### 4. Start Infrastructure

From the directory containing the Docker Compose configuration:

```bash
docker compose up -d
```

Ensure Apache Kafka and MinIO are running before starting the dependent microservices.

Create the configured report storage bucket and initialize the required email templates in the notification database.

### 5. Build the Project

```bash
mvn clean install
```

### 6. Start Microservices

Start the individual Spring Boot applications in the following recommended order:

1. User Service
2. Project Service
3. Execution Service
4. Reporting Service
5. Notification Service

REST APIs can be accessed through their respective service ports using Postman.

## Testing Strategy

The project includes automated tests covering business logic, validation, persistence, asynchronous processing, and event-driven communication.

Testing tools:

- JUnit 5
- Mockito
- Spring integration testing
- Embedded Kafka
- Postman for manual API testing

Key testing scenarios include:

- Business rule and input validation.
- Execution lifecycle transitions.
- Concurrent execution updates.
- Report registration and duplicate prevention.
- Worker ownership and lease recovery.
- Retry scheduling and failure classification.
- Report storage and download validation.
- Kafka event consumption and dead-letter recovery.
- After-commit transaction event handling.
- Email template rendering and attachment handling.

Run the test suite:

```bash
mvn test
```

Run tests for an individual service:

```bash
mvn -pl reporting-service test
```

```bash
mvn -pl notification-service test
```

## Current Project Status

The platform is actively under development.

| Module | Status |
|---|---|
| Project Management | Implemented |
| User Management | Implemented |
| Execution Lifecycle Management | Implemented |
| Automatic and Manual PDF Reporting | Implemented |
| S3-Compatible Report Storage | Implemented |
| Report Retry and Lease Recovery | Implemented |
| Execution Started Notifications | Implemented |
| Execution Completion Notifications | Implemented — testing in progress |
| Spring Security and Authorization | Planned |
| Audit History | Planned |

## Future Enhancements

- Spring Security and JWT-based authentication.
- Role-based access control across microservices.
- Execution correction audit history.
- Report ownership and access authorization.
- Transactional outbox pattern for reliable event publication.
- Improved notification delivery guarantees.
- Centralized logging and distributed tracing.
- API documentation using OpenAPI and Swagger.
- CI/CD automation.

## Key Engineering Concepts Demonstrated

- Microservices architecture
- Event-driven system design
- RESTful API development
- Database-per-service architecture
- Object-oriented programming
- Transaction management
- Concurrency control
- Asynchronous processing
- Inter-service communication
- Fault-tolerant background processing
- Idempotent processing strategies
- Cloud-compatible object storage
- Automated unit and integration testing

## Author

**Ramya P**

Java Backend Developer

GitHub: [pr483365-beep](https://github.com/pr483365-beep)

---

This project is developed as a backend engineering portfolio project to demonstrate practical implementation of scalable, maintainable, and fault-tolerant application design.