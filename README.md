# Java Track

Practice programs from my Java learning track: small examples of core language
features, a console-based **Smart Banking System** assignment, and Spring Boot REST API assignments.

## Contents

### Core Java (`src/core-java`)

| Folder | Topic | What it shows |
|---|---|---|
| [`Oops/Inheritance`](src/core-java/Oops/Inheritance) | Inheritance | `Vehicle` base class extended by `Car` and `Bike` |
| [`Oops/Abstraction`](src/core-java/Oops/Abstraction) | Abstraction | `PaymentService` interface (Credit / UPI) and the abstract `BaseSwitch` class |
| [`Collections`](src/core-java/Collections) | Collections | `ArrayList`, `HashSet` and other collection basics |
| [`Generics`](src/core-java/Generics) | Generics | A generic `BaseError<T>` wrapper used with different data types |
| [`LambdasAndStreams`](src/core-java/LambdasAndStreams) | Lambdas & Streams | `forEach`, `map`, `filter` and other stream operations |
| [`MethodReferences`](src/core-java/MethodReferences) | Method references | `String::toUpperCase` and `System.out::println` compared with the same lambdas |
| [`Concurrency`](src/core-java/Concurrency) | Concurrency | Two `Runnable` tasks running on separate threads |
| [`FileHandling`](src/core-java/FileHandling) | File handling | Writing, reading and inspecting a text file with `java.io` |
| [`SmartBankingSystem`](src/core-java/SmartBankingSystem) | Assignment | Console banking app (details below) |

### Spring Boot (`src/spring-boot`)

| Folder | Topic | What it shows |
|---|---|---|
| [`TasksApi`](src/spring-boot/TasksApi) | Practice | A task list REST API: validation, an in-memory or JDBC repository chosen by profile, an AOP logging aspect and a transactional bulk create |
| [`SmartBankingApi`](src/spring-boot/SmartBankingApi) | Assignment | The banking app as a REST API with JDBC, a connection pool, transactions, JWT security and logging ([README](src/spring-boot/SmartBankingApi/README.md)) |
| [`LeaveManagementApi`](src/spring-boot/LeaveManagementApi) | Assignment | Employee leave and approval REST API with MySQL, JPA, Flyway, JWT roles, transactions, AOP, async emails through Mailpit and Swagger UI ([README](src/spring-boot/LeaveManagementApi/README.md)) |

## Smart Banking System

A menu-driven console app for managing customers, accounts and transactions.
All data is kept in memory.

### Features
- Create customers and open accounts
- Make an initial deposit to activate an account, then deposit, withdraw and transfer
- Check balance and view transaction history (failed attempts are recorded too)
- View all customers

### Business rules
- **Minimum balance:** INR 2,000. The initial deposit must be at least this amount,
  and a withdrawal or transfer can't take the balance below it.
- **Account lifecycle:** a new account starts as `PENDING_INITIAL_DEPOSIT` and becomes
  `ACTIVE` after the initial deposit. Only active accounts can transact.
- **Transaction limit:** INR 10,00,000 per transaction; amounts allow up to 2 decimal places.
- **Unique email** per customer; transfers to the same account are rejected.
- **Generated IDs:** customers `CUST0001`, accounts `SB00000001`, transactions `TXN000001`.

All limits and formats live in `util/BankingConstants.java`.

The REST API version, with account-type minimum balances, JWT login and a database, is in
[`src/spring-boot/SmartBankingApi`](src/spring-boot/SmartBankingApi/README.md). The console app is in
[`src/core-java/SmartBankingSystem`](src/core-java/SmartBankingSystem).

### Structure
```
SmartBankingSystem/
├── Main.java          console menu and output only
├── controller/        BankingController: checks input format, then calls the service
├── validation/        InputValidator: name, email, ID and amount format checks
├── service/           SmartBankingSystem interface + implementation (business rules)
├── entity/            Customer, Account, Transaction
├── enums/             AccountStatus, TransactionType, TransactionStatus
├── exception/         BankingException and its specific subclasses
└── util/              BankingConstants, CurrencyFormatter
```

## Running

### Core Java examples

**Requirements:** JDK 17 or later. Collections, Concurrency, LambdasAndStreams and the two Oops examples print
with `IO.println`, which needs **JDK 25 or later**.

**In VS Code:** open this folder with the Java extensions installed, open any `Main.java` and click **Run**.
Compiled classes go to `bin`, which is not committed.

**From the command line**, run from the repository root. The packages start below `src/core-java`, so that
folder is the source root:

```powershell
javac -d bin (Get-ChildItem -Recurse src/core-java/SmartBankingSystem -Filter *.java).FullName
java -cp bin SmartBankingSystem.Main
```

Another example is compiled the same way and started with its package name, for example
`java -cp bin Generics.Main` after compiling `src/core-java/Generics`.

FileHandling and MethodReferences have no package, and each has its own `Main`, so give each its own
output folder:

```powershell
javac -d bin/FileHandling src/core-java/FileHandling/*.java
java -cp bin/FileHandling Main
```

FileHandling writes and reads `example.txt` in the folder it is started from.

### Spring Boot projects

Each project has its own Maven wrapper, so only a JDK 17 or later is needed. Start one from its folder:

```powershell
cd src/spring-boot/TasksApi
.\mvnw.cmd spring-boot:run
```

SmartBankingApi and LeaveManagementApi need some setup first, described in their READMEs.
