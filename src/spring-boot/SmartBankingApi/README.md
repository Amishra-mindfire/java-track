# Smart Banking API

REST API version of the console Smart Banking System (`src/core-java/SmartBankingSystem`).
Customers register, log in with a JWT, open savings or current accounts, and deposit, withdraw and
transfer money; staff can view everything and freeze accounts.

Built with Spring Boot 4.2 (Java 17), plain JDBC through `JdbcTemplate`, an H2 database, the HikariCP
connection pool, Spring Security with the OAuth2 resource server for JWTs, and SLF4J/Logback for logging.

## Contents

- [Running](#running)
- [Business rules](#business-rules)
- [API](#api)
- [How the assignment topics are covered](#how-the-assignment-topics-are-covered)
- [How the review feedback is addressed](#how-the-review-feedback-is-addressed)
- [Project structure](#project-structure)
- [Configuration](#configuration)
- [Tests](#tests)

## Running

Requires **JDK 17 or later** (Maven is downloaded by the wrapper).

```powershell
./mvnw spring-boot:run                                   # normal run on http://localhost:8080
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev    # also logs SQL, transactions and timings
./mvnw test                                              # run all tests
```

- **Browse the API:** open http://localhost:8080/swagger-ui.html. Run *register*, then *login*, copy
  the `accessToken`, click **Authorize**, paste it, and every request made from the page carries the
  token (it is kept across reloads). The raw OpenAPI description is at http://localhost:8080/v3/api-docs.
- **Try every endpoint:** open `api-requests.http` in IntelliJ IDEA and run the requests from top to
  bottom. Logins save their tokens and new accounts save their numbers for the requests below them.
- **Staff login:** `admin@smartbank.example` / `Admin@12345`, created at first startup.
- **Database:** stored in `./data` (not committed). Delete the folder to start empty.
  Browse it at http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./data/bankingdb`, user `sa`, no password).
- **Logs:** `logs/banking.log` (application) and `logs/audit.log` (money movements and security events).
- **Secrets:** the JWT key and admin password in `application.properties` are development defaults.
  Set the `JWT_SECRET` (base64, at least 32 bytes) and `ADMIN_PASSWORD` environment variables in any
  real environment.

## Business rules

| Rule | Detail |
|---|---|
| **Account lifecycle** | A new account gets its number immediately but is `PENDING_INITIAL_DEPOSIT` with a zero balance. Only an initial deposit can activate it. Staff can freeze and unfreeze an `ACTIVE` account; its owner can close it, which pays out the balance. |
| **Minimum balance by account type** | `SAVINGS` ₹2,000, `CURRENT` ₹10,000. The initial deposit must be at least this amount, and a withdrawal or transfer may not take the balance below it. |
| **Limits** | ₹10,00,000 per transaction, ₹2,00,000 per account per day for withdrawals and outgoing transfers, 5 open accounts per customer. |
| **Customers** | Must be at least 18. Email and phone number must be unique. |
| **Ownership** | Customers can only use and view their own accounts. Staff can view any account but cannot move a customer's money. |
| **Failed attempts** | A refused money movement is kept in the history as `FAILED` with the reason. |
| **Generated IDs** | Customers `CUST0001`, accounts `SB00000001`, transactions `TXN000001`. |

### Input formats (checked before any business rule)

| Field | Format |
|---|---|
| Full name | 2 to 50 characters: letters, spaces, `.`, `'`, `-` (extra spaces are collapsed) |
| Email | Valid address with a domain ending such as `.com` (stored lower-cased) |
| Phone | 10-digit Indian mobile number starting with 6, 7, 8 or 9 |
| Date of birth | `yyyy-MM-dd`, in the past |
| Password | 8 to 64 characters with an upper-case letter, a lower-case letter, a digit and a symbol |
| Amount | Greater than zero, at most 2 decimal places |
| Account number | `SB` followed by 8 digits |

## API

All endpoints except register, login, health and the API documentation need the header
`Authorization: Bearer <token>`. The same list, with request and response schemas, is in Swagger UI.

| Method | Path | Role | Description |
|---|---|---|---|
| POST | `/api/auth/register` | public | Register a customer and their login → 201 |
| POST | `/api/auth/login` | public | Log in → `accessToken` valid for 30 minutes |
| GET | `/api/customers/me` | CUSTOMER | Own profile |
| GET | `/api/customers/{customerId}` | owner or ADMIN | One profile |
| GET | `/api/customers` | ADMIN | All customers |
| POST | `/api/accounts` | CUSTOMER | Open an account: `{"accountType": "SAVINGS"}` → 201, pending |
| GET | `/api/accounts` | CUSTOMER | Own accounts |
| GET | `/api/accounts/{accountNumber}` | owner or ADMIN | Balance, status and minimum balance |
| POST | `/api/accounts/{accountNumber}/initial-deposit` | CUSTOMER (owner) | Fund and activate: `{"amount": 2500}` |
| POST | `/api/accounts/{accountNumber}/deposit` | CUSTOMER (owner) | `{"amount": 500.50}` |
| POST | `/api/accounts/{accountNumber}/withdraw` | CUSTOMER (owner) | `{"amount": 1000}` |
| POST | `/api/transfers` | CUSTOMER (owner of source) | `{"fromAccount": "SB00000001", "toAccount": "SB00000002", "amount": 2000}` |
| GET | `/api/accounts/{accountNumber}/transactions` | owner or ADMIN | History, newest first, failed attempts included |
| POST | `/api/accounts/{accountNumber}/close` | CUSTOMER (owner) | Pay out the balance and close |
| POST | `/api/accounts/{accountNumber}/freeze` | ADMIN | Block all transactions |
| POST | `/api/accounts/{accountNumber}/unfreeze` | ADMIN | Allow transactions again |
| GET | `/actuator/health` | public | Application and database health |
| GET | `/actuator/metrics/hikaricp.connections.active` | ADMIN | Connection pool usage (any `/actuator/metrics/...`) |

### Errors

Every error uses the same [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) `ProblemDetail` JSON:

```json
{
  "title": "Minimum balance required",
  "status": 422,
  "detail": "A minimum balance of ₹2,000.00 must be kept in a SAVINGS account. You can debit at most ₹500.00.",
  "instance": "/api/accounts/SB00000001/withdraw",
  "timestamp": "2026-12-10T13:43:28Z"
}
```

Validation errors add an `errors` object mapping each field to its message.

| Status | Meaning |
|---|---|
| 400 | Malformed input: bad JSON, wrong type, or a field fails its format check |
| 401 | No token, an invalid or expired token, or wrong login credentials |
| 403 | Logged in, but not allowed: wrong role, or someone else's account |
| 404 | The customer or account does not exist |
| 409 | Clashes with the current state: account pending, frozen or closed; email already registered; account limit reached |
| 422 | Well-formed, but a bank rule refuses it: minimum balance, limits, under 18, same-account transfer |
| 500 | Unexpected error; details are logged, never returned |

Every response has an `X-Request-Id` header. Search `logs/banking.log` for it to see every line
logged for that request.

## How the assignment topics are covered

| Topic | Where | How |
|---|---|---|
| **MVC pattern** | `controller/`, `dto/`, `service/`, `model/` | Controllers handle HTTP only and call one service method; services hold the rules (model); response DTOs define the JSON (view). |
| **JDBC** | `repository/Jdbc*Repository`, `schema.sql` | `NamedParameterJdbcTemplate` with named parameters (no SQL injection), `RowMapper`s, sequences for IDs, `SELECT ... FOR UPDATE` row locks, and constraints in the schema (unique, foreign key, `CHECK (balance >= 0)`). |
| **Connection pool** | `application.properties`, `ConnectionPoolInfoLogger` | HikariCP with explicit pool size, timeouts, max lifetime and leak detection; settings logged at startup; live usage through Actuator metrics. |
| **Transaction management** | `TransactionServiceImpl`, `TransactionRecorder`, `AccountServiceImpl` | Every money movement is one `@Transactional` unit; rows are locked in a fixed order to avoid deadlocks; failed attempts are saved with `REQUIRES_NEW` so they survive the rollback; `MANDATORY` guards lock helpers; reads are `readOnly`. |
| **JWT based security** | `config/SecurityConfig`, `service/AuthServiceImpl`, `service/JwtTokenService`, `security/` | Spring Security with the OAuth2 resource server: HS256 tokens issued at login and verified on every request (signature, expiry, issuer); stateless sessions; BCrypt passwords; roles checked with `@PreAuthorize`; ownership checked in the services. |
| **Logging** | `logback-spring.xml`, `logging/` | SLF4J/Logback with console, a rolling application log and a separate audit log; a request ID and the user on every line through the MDC; an AOP aspect timing service calls; audit entries written after commit; no passwords or hashes in any log. |
| **Exception handling** | `exception/` | A `BankingException` hierarchy where each exception carries its HTTP status; one `@RestControllerAdvice` turns every error, including security errors, into `ProblemDetail`; unexpected errors are logged but hidden from clients. |
| **Dependency management** | `pom.xml` | Maven with the Spring Boot parent BOM (no hand-picked versions, except springdoc, which Boot does not manage and is pinned in one `springdoc.version` property), starters, correct scopes (`runtime` for the H2 driver, `test` for test libraries) and the Maven wrapper for a reproducible build. |
| **Modular design** | package layout, `package-info.java` | One package per layer (`controller`, `service`, `repository`, `model`, ...). Dependencies point one way, `controller → service → repository → model`, with no cycles; services are interfaces, so callers depend on contracts, not implementations. |

## How the review feedback is addressed

| Review point | What was done |
|---|---|
| 1. Validate every input and edge case | Format rules on every field (table above). Business rules for age, uniqueness, account state, ownership, per-transaction and daily limits, minimum balance, same-account transfers, maximum accounts and closing. The database enforces the critical ones again. |
| 1. Minimum balance, e.g. 2,000 or 10,000 | Set per account type on `AccountType`: savings ₹2,000, current ₹10,000. Withdrawals and transfers below it are refused. |
| 1. "The initial deposit must be at least ₹2,000" | Exact message, using the minimum of the chosen account type. |
| 1. Generate the number but keep the account pending | Opening an account generates `SB...` and sets `PENDING_INITIAL_DEPOSIT`; only the initial deposit activates it. |
| 2. Validation in the controller, rules in the service | Bean Validation on request DTOs checks format before the controller runs; every business rule lives in a service. |
| 3. Documentation and comments | Javadoc on every class and public method, `package-info.java` for every package, comments on configuration, and this README. |
| 4. Custom exceptions | `BankingException` and 13 specific subclasses, each mapped to the right HTTP status. |
| 5. No duplicated blocks | Shared helpers such as `checkDebit`, `attempt`, `ensureMinimumBalance`, `SequenceIdGenerator`, the `@AccountNumber` constraint and `AuditLog`. |
| 6. Meaningful commits | One commit per stage, each describing what it adds. |

### Second review

| Review point | What was done |
|---|---|
| Folder structure hard to traverse (each feature had its own `controller`, `service`, `dto`, ...) | Flattened into one package per layer: all controllers in `controller/`, all services in `service/`, and so on (see below). Files were moved with `git mv`, so their history is kept. |

## Project structure

```
src/main/java/com/example/banking
├── SmartBankingApplication.java
├── controller/   REST endpoints        AuthController, CustomerController, AccountController, TransactionController
├── dto/          request/response      RegisterRequest, LoginRequest, TokenResponse, CustomerResponse,
│                 bodies                OpenAccountRequest, AccountResponse, AmountRequest, TransferRequest,
│                                       TransactionResponse
├── service/      business rules and    AuthService(Impl), JwtTokenService, CustomerService(Impl),
│                 transactions          AccountService(Impl), TransactionService(Impl), TransactionRecorder
├── repository/   JDBC data access      CustomerRepository, AccountRepository, TransactionRepository,
│                                       UserRepository (+ Jdbc... implementations), SequenceIdGenerator
├── model/        domain types          Customer, Account, AccountType, AccountStatus, Transaction,
│                                       TransactionType, TransactionStatus, AppUser, Role
├── exception/    errors                BankingException and its 13 subclasses, GlobalExceptionHandler
├── config/       Spring setup          SecurityConfig, SecurityProperties, BankingProperties, OpenApiConfig,
│                                       WebConfig, ClockConfig, ConnectionPoolInfoLogger, AdminUserInitializer
├── security/     the current user      Caller, CallerArgumentResolver, JwtClaims, ProblemDetailSecurityHandler
├── logging/      logs and audit        RequestLoggingFilter, AuthenticatedUserMdcFilter, ServiceTimingAspect,
│                                       AuditLog, MdcKeys
├── validation/   shared input rules    AccountNumber, InputNormalizer
└── util/         helpers               Money

Dependencies point one way: controller → service → repository → model.

src/main/resources
├── application.properties   bank limits, database, connection pool, security, logging
├── schema.sql               tables, sequences, constraints and indexes
└── logback-spring.xml       log outputs, patterns, retention and the dev profile
```

## Configuration

| Property | Default | Meaning |
|---|---|---|
| `banking.max-transaction-amount` | `1000000.00` | Largest single movement |
| `banking.daily-withdrawal-limit` | `200000.00` | Most money that can leave one account per day |
| `banking.max-accounts-per-customer` | `5` | Open accounts per customer |
| `banking.security.jwt-secret` | env `JWT_SECRET` | Base64 HMAC key, at least 256 bits |
| `banking.security.token-validity` | `30m` | Token lifetime |
| `banking.security.admin-password` | env `ADMIN_PASSWORD` | Staff login password |
| `banking.logging.dir` | `logs` | Folder for the log files |
| `banking.logging.slow-call-threshold` | `500ms` | Service calls slower than this are logged as warnings |
| `spring.datasource.hikari.*` | see file | Connection pool sizing and timeouts |
| `springdoc.swagger-ui.*` | see file | Swagger UI: keep the token across reloads, sort groups, show request times |

## Tests

46 tests; `./mvnw test` runs them all against an in-memory database (test profile).

| Test class | Kind | Covers |
|---|---|---|
| `CustomerServiceImplTest` | unit (Mockito) | Age limit at its exact boundary, duplicates, profile visibility |
| `TransactionServiceImplTest` | unit (Mockito) | Minimum balance by type, initial deposit, daily and per-transaction limits, frozen accounts, transfers |
| `JdbcRepositoriesTest` | database | SQL, generated IDs, unique and check constraints, daily totals |
| `TransactionManagementTest` | database | Rollback of a failed transfer, failed entries surviving rollback, concurrent withdrawals, the `MANDATORY` guard |
| `BankingApiTest` | end to end (MockMvc) | Registration, login, JWT rejection, roles, ownership, the full account lifecycle, error responses |
| `LoggingTest` | end to end | Request IDs, the user in log lines, audit entries, passwords never logged |
| `OpenApiDocsTest` | end to end | API docs and Swagger UI are public, list every endpoint, show the JWT scheme, hide `Caller` |
| `SmartBankingApplicationTests` | smoke | The application starts |
