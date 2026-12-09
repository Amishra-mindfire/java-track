# Smart Banking API

REST API version of the console Smart Banking System (`src/core-java/SmartBankingSystem`),
built with Spring Boot 4.2, plain JDBC (`JdbcTemplate`) and an H2 database.

## Running

Requires JDK 17 or later.

```powershell
./mvnw spring-boot:run
```

## Structure

The code is split into feature modules, each with its own layers:

```
com.example.banking
├── common/        configuration, base exception, error handling, logging
├── auth/          registration, login, JWT and security configuration
├── customer/      customer profiles
├── account/       opening accounts and the account lifecycle
└── transaction/   deposits, withdrawals, transfers and history
```
