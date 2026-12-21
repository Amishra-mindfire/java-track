# Test results

Results of `./mvnw test` on 21 December 2026: Java 17.0.21.1 (Temurin), Spring Boot 4.2.0, Windows 11.

| Run | Database | Test classes | Tests | Failures | Errors | Skipped | Time |
|---|---|---|---|---|---|---|---|
| Full suite | H2 in MySQL mode (in memory) | 33 | 249 | 0 | 0 | 0 | 83 s |
| Database tests | MySQL 8.4.13 | 11 | 50 | 0 | 0 | 0 | 66 s |

The full suite needs no database server. Every test that uses the application's database was also run on
MySQL; afterwards the database was as empty as before, because the tests roll back or delete what they
create. (`MoveRoleMigrationTest` always uses a separate scratch database, so it was not repeated.) How to repeat
both runs is described in the README, under *Tests*.

## Unit tests (JUnit 5 + Mockito `@Mock` / `@InjectMocks`)

| Test class | Tests | Passed | Also on MySQL | Covers |
|---|---|---|---|---|
| `aspect.AuditAspectTest` | 5 | 5 | not needed | Audit lines: action, target, actor, outcome; no personal data |
| `aspect.ExecutionTimeAspectTest` | 3 | 3 | not needed | Durations logged, slow calls as warnings, arguments never logged |
| `config.AdminAccountInitializerTest` | 4 | 4 | not needed | First administrator from environment variables, only when none exists |
| `dto.EmployeeRequestTest` | 17 | 17 | not needed | Input clean-up and format rules for employees |
| `logging.RequestLoggingFilterTest` | 9 | 9 | not needed | Request IDs, safe client IDs, no query strings in the log |
| `mapper.EmployeeMapperTest` | 2 | 2 | not needed | Entity and DTO conversion |
| `service.AuthServiceImplTest` | 8 | 8 | not needed | Login rules, same answer for unknown emails, password change |
| `service.EmailNotificationServiceTest` | 3 | 3 | not needed | Email content; address never logged |
| `service.EmployeeServiceImplTest` | 23 | 23 | not needed | Employee rules: unique email, valid managers, no circles, roles, ownership |
| `service.LeaveBalanceServiceImplTest` | 6 | 6 | not needed | Entitlements, used, pending and available days |
| `service.LeaveRequestServiceImplTest` | 19 | 19 | not needed | Leave rules and the approval workflow |
| `util.WorkingDaysTest` | 6 | 6 | not needed | Weekends not counted |
| `validation.PasswordValidatorTest` | 13 | 13 | not needed | Password strength and BCrypt's 72-byte limit |

## Controller tests (MockMvc, service mocked)

| Test class | Tests | Passed | Also on MySQL | Covers |
|---|---|---|---|---|
| `controller.EmployeeControllerTest` | 8 | 8 | not needed | Status codes, JSON, validation, paging and sorting of employee endpoints |
| `controller.LeaveRequestControllerTest` | 8 | 8 | not needed | Status codes, JSON and validation of leave endpoints |
| `exception.GlobalExceptionHandlerTest` | 13 | 13 | not needed | One error format for every exception; no internals or personal data |

## Security tests (MockMvc with real JWT checks)

| Test class | Tests | Passed | Also on MySQL | Covers |
|---|---|---|---|---|
| `security.AuthenticationTest` | 7 | 7 | not needed | Successful and failed login; missing, expired, forged and foreign tokens |
| `security.AuthorizationTest` | 21 | 21 | not needed | Every role against every employee endpoint; refused calls never reach the service |

## Repository tests (`@DataJpaTest`, real SQL)

| Test class | Tests | Passed | Also on MySQL | Covers |
|---|---|---|---|---|
| `migration.MoveRoleMigrationTest` | 1 | 1 | not needed | Migration V2 keeps roles of existing data |
| `repository.EmployeeRepositoryTest` | 6 | 6 | yes, 6 passed | Constraints, filters, paging, row lock, no emails in the log |
| `repository.LeaveBalanceRepositoryTest` | 4 | 4 | yes, 4 passed | Unique balances, no overdrawn balance even with plain SQL |
| `repository.LeaveRequestRepositoryTest` | 10 | 10 | yes, 10 passed | Overlap and pending-day queries, visibility per role, date check |
| `repository.UserAccountRepositoryTest` | 2 | 2 | yes, 2 passed | One login per employee, login lookup in one query |

## Configuration tests

| Test class | Tests | Passed | Also on MySQL | Covers |
|---|---|---|---|---|
| `config.AppPropertiesTest` | 3 | 3 | not needed | Settings checked at startup; invalid time zone stops the app |
| `config.ProfileConfigurationTest` | 19 | 19 | not needed | DEV, QA and PROD settings; no secret in any profile; Mailpit everywhere |
| `docs.OpenApiDisabledTest` | 1 | 1 | not needed | Documentation really disappears when switched off (PROD) |

## End-to-end tests (whole application through HTTP)

| Test class | Tests | Passed | Also on MySQL | Covers |
|---|---|---|---|---|
| `docs.OpenApiDocsTest` | 6 | 6 | yes, 6 passed | Every served endpoint documented, errors in problem format, login scheme |
| `EmployeeApiTest` | 4 | 4 | yes, 4 passed | Employees end to end, including who may see whom |
| `LeaveApiTest` | 6 | 6 | yes, 6 passed | Leave workflow end to end: apply, approve, reject, cancel, balances, scopes |
| `LeaveManagementApplicationTests` | 1 | 1 | yes, 1 passed | The application starts with the real configuration and migrations |

## Transaction, concurrency, async and audit tests (real commits and threads)

| Test class | Tests | Passed | Also on MySQL | Covers |
|---|---|---|---|---|
| `transaction.AuditLogTest` | 2 | 2 | yes, 2 passed | Audit log written by the real services after commit |
| `transaction.LeaveNotificationTest` | 5 | 5 | yes, 5 passed | Email on another thread, after commit only, decision survives a mail failure |
| `transaction.LeaveTransactionTest` | 4 | 4 | yes, 4 passed | Rollback of a failed approval; parallel applications and approvals |

## Proving that the concurrency tests work

The two parallel tests in `LeaveTransactionTest` were also run on a copy of the code with the row locks
removed. Both failed there: all four parallel applications were accepted and took 20 days from a balance
of 12. With the locks they pass, so the tests detect the problem and the locks fix it.
