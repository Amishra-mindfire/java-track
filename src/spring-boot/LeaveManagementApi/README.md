# Leave Management API

A REST API for employee leave. Employees apply for leave, their manager or an administrator approves or
rejects it, approved days come off yearly balances, and the employee gets an email about the decision.

Built with Java 17, Spring Boot 4.2, Spring Data JPA, MySQL 8.4 with Flyway migrations, Spring Security
with JWT, and Maven.

## Contents

- [Features](#features)
- [How the assignment is covered](#how-the-assignment-is-covered)
- [Setup](#setup)
- [Running](#running)
- [Trying the API](#trying-the-api)
- [Endpoints](#endpoints)
- [Business rules](#business-rules)
- [Errors](#errors)
- [Configuration](#configuration)
- [Logging and audit](#logging-and-audit)
- [Tests](#tests)
- [Project structure](#project-structure)
- [Design decisions and limitations](#design-decisions-and-limitations)
- [Troubleshooting](#troubleshooting)

## Features

| Area | What it does |
|---|---|
| Employees | Create, view, update and deactivate employees, with paging, sorting, filtering and search. Each employee has a manager, a role and a login. |
| Leave requests | Apply, edit, delete, approve, reject and cancel, with checks for dates, overlaps and balances. |
| Leave balances | Yearly days per leave type (casual 12, sick 10, earned 15), with used, pending and available days. |
| Security | JWT login, three roles (EMPLOYEE, MANAGER, ADMIN), and rules about whose data each user may see. |
| Notifications | An email about every approval and rejection, sent in the background after the commit. Mailpit catches them, so no real email is ever sent. |
| Operations | DEV, QA and PROD profiles, request IDs in every log line, an audit log, timing of every service call, and a health endpoint. |
| Documentation | Swagger UI with every endpoint, and a file of sample requests. |

## How the assignment is covered

| Requirement | Where |
|---|---|
| 1. REST APIs with paging, sorting, filtering and validation | `controller/` with `PageResponse`, `SortValidator`, `EmployeeSpecifications`, `LeaveRequestSpecifications`; Bean Validation on every request DTO, including the custom `@ValidPassword` |
| 2. OOP and layered architecture | One package per layer: `controller`, `service` (interface + implementation), `repository`, `dto`, `entity`, `mapper`, `exception`. Entities change only through methods such as `approve()` or `deduct()`, never through setters. |
| 3. MySQL, JPA, relationships, custom queries, constraints | `entity/` (self-referencing manager, one-to-one login, many-to-one balances and requests); JPQL in the repositories; Flyway migrations with unique, foreign key and check constraints |
| 4. JWT security with roles and ownership | `config/SecurityConfig`, `security/`, `@PreAuthorize` on endpoints, `AccessRules` in the services |
| 5. Global exception handling and logging | `exception/GlobalExceptionHandler` (`@RestControllerAdvice`), 7 custom exceptions with a common base class, `logging/RequestLoggingFilter`; personal data kept out of logs |
| 6. Transactions | `LeaveRequestServiceImpl`: approving changes the request and the balance in one `@Transactional` unit; row locks against parallel requests; `Propagation.MANDATORY` on balance changes; tested in `LeaveTransactionTest` |
| 7. AOP and `@Async` | `aspect/ExecutionTimeAspect`, `aspect/AuditAspect` with `@Audited`; `event/LeaveDecidedListener` (`@Async` + `@TransactionalEventListener`) |
| 8. Profiles and dependencies | `application.yml` + `application-{dev,qa,prod}.yml`, secrets only from environment variables, Maven with the Spring Boot BOM |
| 9. Tests | 249 tests: JUnit 5 and Mockito (`@Mock`, `@InjectMocks`), `@DataJpaTest`, MockMvc, security tests. See [docs/test-results.md](docs/test-results.md). |
| 10. Best practices and deliverables | Constructor injection everywhere, Javadoc on every class and method (checked with `javadoc -Xdoclint:all`), Swagger UI, [database/setup.sql](database/setup.sql), [api-requests.http](api-requests.http), [test results](docs/test-results.md) |

## Setup

### 1. Install

| Software | Version | Notes |
|---|---|---|
| JDK | 17 or later | Maven comes with the project (`mvnw`), so it does not need installing. |
| MySQL | 8.4 | MySQL Community Server, running on port 3306. |
| Mailpit | any | Optional: only needed to see the emails. `winget install -e --id axllent.mailpit` |

### 2. Create the database

Run [database/setup.sql](database/setup.sql) once as MySQL's root user, from this project's folder:

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -p -e "source database/setup.sql"
```

It creates the empty `leave_management` database and a `leave_app` user that can use only that database.
MySQL prints the user's random password once, in the *generated password* column; keep it for step 3.
The script creates no tables: Flyway does that from `src/main/resources/db/migration` when the application
starts for the first time.

### 3. Set the environment variables

No password or key is stored in the project. Set these for your Windows user, then restart your terminal
or IDE so it sees them:

```powershell
[Environment]::SetEnvironmentVariable('DB_PASSWORD', (Read-Host 'Password of leave_app'), 'User')
```

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Environment]::SetEnvironmentVariable('JWT_SECRET', [Convert]::ToBase64String($b), 'User')
```

```powershell
[Environment]::SetEnvironmentVariable('ADMIN_EMAIL', 'admin@example.com', 'User')
```

```powershell
[Environment]::SetEnvironmentVariable('ADMIN_PASSWORD', (Read-Host 'First admin password'), 'User')
```

| Variable | Needed | Purpose |
|---|---|---|
| `DB_PASSWORD` | always | Password of the `leave_app` database user |
| `JWT_SECRET` | always | Key that signs login tokens: base64, at least 32 bytes. The application does not start without it. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | first start | The first administrator, created while no active one exists. The password needs 8 to 64 characters with an upper-case letter, a lower-case letter, a digit and a symbol. |
| `DB_URL`, `DB_USERNAME` | QA, PROD | Database address and user; DEV defaults to the local `leave_management` and `leave_app` |

All other settings have defaults; see [Configuration](#configuration).

### 4. Start Mailpit (optional)

```powershell
mailpit
```

Emails then appear at http://localhost:8025. Without Mailpit the API works the same; the failed emails are
only logged.

## Running

```powershell
.\mvnw.cmd spring-boot:run
```

This uses the DEV profile and listens on http://localhost:8080. Check that it is up at
http://localhost:8080/actuator/health. To run another profile, or the packaged jar:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=qa"
```

```powershell
.\mvnw.cmd package; java -jar target\leave-management-api-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

| | DEV | QA | PROD |
|---|---|---|---|
| Database | local default | `DB_URL`, required | `DB_URL`, required |
| Log level of the application | DEBUG, with SQL | DEBUG | INFO, everything else WARN |
| Log file | none | `logs/leave-management-api.log` | same, rotated at 20 MB, kept 30 days |
| Health details | shown | hidden | hidden |
| Swagger UI | on | on | off |
| Emails | Mailpit | Mailpit | Mailpit |

## Trying the API

**Swagger UI:** open http://localhost:8080/swagger-ui.html. Run *POST /api/auth/login* with the
administrator's email and password, copy the `accessToken`, click **Authorize** and paste it. Every request
from the page then carries the token. The raw description is at http://localhost:8080/v3/api-docs.

**Sample requests:** [api-requests.http](api-requests.http) walks through a working day in 34 requests:
the administrator creates a manager and two employees, an employee applies for leave, the manager approves
one request and rejects another, and the main error cases follow. Open it in IntelliJ IDEA, set
`@adminEmail` and `@adminPassword` at the top, and run the requests from top to bottom. Logins save their
tokens and new records their IDs for the requests below them.

## Endpoints

All endpoints except login, health and the documentation need `Authorization: Bearer <token>`.

| Method | Path | Who | Description |
|---|---|---|---|
| POST | `/api/auth/login` | everyone | Log in; returns a token valid for 30 minutes |
| PUT | `/api/auth/password` | any role | Change your own password |
| POST | `/api/employees` | ADMIN | Add an employee with role and first password |
| GET | `/api/employees` | ADMIN, MANAGER | List: everyone for ADMIN, direct reports for MANAGER |
| GET | `/api/employees/me` | any role | Your own details |
| GET | `/api/employees/{id}` | see rules | One employee |
| PUT | `/api/employees/{id}` | ADMIN | Replace an employee's details |
| PUT | `/api/employees/{id}/role` | ADMIN | Give an employee another role |
| DELETE | `/api/employees/{id}` | ADMIN | Mark an employee as having left |
| GET | `/api/employees/me/leave-balances` | any role | Your balances; `?year=` for another year |
| GET | `/api/employees/{id}/leave-balances` | see rules | An employee's balances |
| POST | `/api/leave-requests` | any role | Apply for leave |
| GET | `/api/leave-requests` | any role | List, limited to what the user may see |
| GET | `/api/leave-requests/{id}` | see rules | One request |
| PUT | `/api/leave-requests/{id}` | owner | Change your pending request |
| DELETE | `/api/leave-requests/{id}` | owner | Delete your pending request |
| POST | `/api/leave-requests/{id}/approve` | MANAGER, ADMIN | Approve; optional comment |
| POST | `/api/leave-requests/{id}/reject` | MANAGER, ADMIN | Reject; a reason is required |
| POST | `/api/leave-requests/{id}/cancel` | owner | Cancel pending leave, or approved leave before it starts |
| GET | `/actuator/health` | everyone | Whether the application and the database are up |

**Lists** take `page` (from 0), `size` (default 20, at most 100) and `sort`, e.g. `sort=joiningDate,desc`.
Employees filter by `department`, `status`, `managerId` and `search` (name or email); leave requests by
`employeeId`, `status`, `leaveType`, `from` and `to`. Sorting is limited to the fields the API shows.

## Business rules

| Rule | Detail |
|---|---|
| Who sees what | ADMIN sees everyone. MANAGER sees themselves and their direct reports. EMPLOYEE sees themselves. |
| Who decides | The employee's manager or an ADMIN, never on their own leave. Employees without a manager are decided by an ADMIN. |
| Managers | Must have the MANAGER or ADMIN role, be active, and not report to the employee, directly or through others. |
| Status flow | `PENDING` -> `APPROVED` or `REJECTED`; `PENDING` or not-yet-started `APPROVED` -> `CANCELLED`. Only `PENDING` requests can be edited or deleted. |
| Applying | Not in the past, within one calendar year, at least one weekday, no overlap with pending or approved leave, and no more days than available. |
| Days | Saturdays and Sundays are not counted. Pending requests already count against the available days. |
| Balances | Approving takes the days; cancelling approved leave gives them back; rejecting changes nothing. |
| Leaving | A deactivated employee cannot log in, and their pending requests are cancelled. Their data is kept for the history. Nobody can deactivate themselves or change their own role. |
| Emails | Sent for approvals and rejections only, after the commit. |

## Errors

Every error has the same [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) format:

```json
{
  "title": "Not allowed",
  "status": 422,
  "detail": "Not enough CASUAL leave: 7 days available, 10 requested.",
  "instance": "/api/leave-requests",
  "timestamp": "2026-12-21T10:15:30Z"
}
```

Validation errors add `errors`, with one message per field.

| Status | Meaning |
|---|---|
| 400 | Malformed input: invalid JSON, a wrong type, a failed field rule, or an unknown sort field |
| 401 | No token, an invalid or expired one, or a wrong email or password |
| 403 | The role or the ownership rules do not allow it |
| 404 | No such employee, request or address |
| 409 | Clashes with existing data: email in use, overlapping leave, already decided, changed by someone else |
| 422 | Well-formed, but a business rule refuses it |
| 500 | Unexpected error; details only in the log |

## Configuration

Settings are in `src/main/resources/application.yml`, with one file per profile on top. Environment
variables override them.

| Variable | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev`, `qa` or `prod` |
| `PORT` | `8080` | HTTP port |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | DEV: local database and `leave_app` | Database connection |
| `DB_POOL_SIZE` | `10` | Largest number of database connections (PROD) |
| `JWT_SECRET` | none | Token signing key |
| `JWT_VALIDITY` | `30m` | How long a token is valid |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | none | First administrator |
| `MAIL_HOST`, `MAIL_PORT` | `localhost`, `1025` | Mail server: Mailpit. Never point these at a real mail server. |
| `MAIL_FROM` | `no-reply@leave-management.example` | Sender of the emails |
| `APP_TIME_ZONE` | `Asia/Kolkata` | Decides what "today" is |
| `SLOW_CALL_THRESHOLD` | `500ms` | Service calls slower than this are logged as warnings |
| `LOG_FILE` | `logs/leave-management-api.log` | Log file in QA and PROD |

Leave entitlements are under `app.leave.entitlements` in `application.yml`.

## Logging and audit

- **Request IDs:** every request gets an ID, returned in the `X-Request-Id` header and printed on every log
  line of that request, including lines from the email thread. Search the log for it to follow a request.
- **Request log:** one line per request: method, path, status and duration. Query strings are left out.
- **Timing:** `ExecutionTimeAspect` logs the duration of every service call at DEBUG, and slow calls at WARN.
- **Audit log:** `AuditAspect` writes one line per change to the `AUDIT` logger, including refused attempts:
  `action=APPROVE_LEAVE target=30 actor=7 outcome=SUCCESS`. Success is written only after the commit.
- **No personal data:** passwords, tokens, emails and comments never reach the logs; errors from the
  database or the mail server are logged without the values they contain.

## Tests

```powershell
.\mvnw.cmd test
```

This runs all 249 tests in about two minutes on an in-memory H2 database in MySQL mode, so no server is
needed. The tests that use the database can also run on MySQL. They roll back or delete what they create:

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/leave_management'; $env:SPRING_DATASOURCE_USERNAME='leave_app'; $env:SPRING_DATASOURCE_PASSWORD=$env:DB_PASSWORD; .\mvnw.cmd test "-Dtest=*RepositoryTest,LeaveManagementApplicationTests,EmployeeApiTest,LeaveApiTest,LeaveTransactionTest,LeaveNotificationTest,AuditLogTest,OpenApiDocsTest"
```

Results of both runs, per test class: [docs/test-results.md](docs/test-results.md).

| Kind | Examples |
|---|---|
| Unit tests with Mockito `@Mock` and `@InjectMocks` | `EmployeeServiceImplTest`, `LeaveRequestServiceImplTest`, `AuthServiceImplTest` |
| Repository tests (`@DataJpaTest`) | `LeaveRequestRepositoryTest`: overlap query, visibility per role, constraints |
| Controller tests (MockMvc) | `EmployeeControllerTest`, `LeaveRequestControllerTest`, `GlobalExceptionHandlerTest` |
| Security tests | `AuthenticationTest`: valid, missing, expired, forged tokens; `AuthorizationTest`: every role against every endpoint |
| End-to-end | `LeaveApiTest`: the whole workflow through HTTP |
| Transactions and concurrency | `LeaveTransactionTest`: rollback of a failed approval; parallel applications and approvals |
| Async and audit | `LeaveNotificationTest`, `AuditLogTest` |

## Project structure

```
src/main/java/com/example/leave
├── LeaveManagementApplication.java
├── controller/   REST endpoints: HTTP and input format only
├── service/      business rules and transactions; interfaces with implementations
├── repository/   Spring Data repositories, custom queries, filter specifications
├── entity/       JPA entities and their enums
├── dto/          request and response bodies
├── mapper/       conversion between entities and DTOs
├── exception/    custom exceptions and the global handler
├── security/     JWT tokens and the logged-in user
├── aspect/       execution timing and audit log
├── event/        the leave decision event and its async listener
├── logging/      request IDs and the request log
├── validation/   input clean-up, sort and password rules
├── config/       Spring configuration and typed settings
└── util/         working-day counting

src/main/resources
├── application.yml, application-{dev,qa,prod}.yml
└── db/migration/   V1 tables and constraints, V2 role moved to employees

database/setup.sql    one-time database and user setup
api-requests.http     sample requests
docs/test-results.md  test results
```

Dependencies point one way: controller -> service -> repository -> entity.

## Design decisions and limitations

- **Flyway owns the schema.** Hibernate only checks that the entities match (`ddl-auto: validate`), so no
  environment's tables are ever changed by surprise.
- **Concurrency.** Every change to an employee's leave first locks that employee's row, so parallel requests
  cannot both pass the balance or overlap checks. Optimistic locking (`@Version`) covers the rest.
- **Emails are simulated.** Every profile sends to Mailpit, which delivers nothing.
- **Tokens cannot be withdrawn.** After a deactivation, a role change or a new password, an existing token
  keeps working until it expires, at most 30 minutes. This is the usual trade-off of stateless tokens.
- **Not included:** public holidays, half days, backdated sick leave, administrators resetting other users'
  passwords, and Docker. These would be the next steps.

## Troubleshooting

| Problem | Fix |
|---|---|
| `Could not resolve placeholder 'JWT_SECRET'` | Set `JWT_SECRET` (setup step 3) and restart the terminal or IDE. |
| `Access denied for user 'leave_app'` | `DB_PASSWORD` is missing or wrong. A new password can be generated with the last line of `database/setup.sql`. |
| `No administrator exists` in the log | Set `ADMIN_EMAIL` and `ADMIN_PASSWORD`, then restart. |
| `Unable to establish loopback connection` when starting | A Windows problem with Java's temporary folder. Run `$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=$env:USERPROFILE"` in the same terminal first. |
| `Notification for leave request ... failed: ConnectException` | Mailpit is not running; the decision itself was saved. |
