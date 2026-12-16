-- First version of the schema. Flyway runs this once per database and remembers that it did.
-- Never edit a migration after it has been used: add V2__..., V3__... instead.
--
-- The constraints repeat the most important business rules, so the data stays valid even if a bug in
-- the application, or someone with direct database access, tries to break them.

CREATE TABLE employees (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    first_name   VARCHAR(50)  NOT NULL,
    last_name    VARCHAR(50)  NOT NULL,
    email        VARCHAR(254) NOT NULL,
    department   VARCHAR(50)  NOT NULL,
    designation  VARCHAR(100) NOT NULL,
    joining_date DATE         NOT NULL,
    status       VARCHAR(20)  NOT NULL,
    -- The employee's manager is another row of this table; NULL means they have none.
    manager_id   BIGINT,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    -- Incremented on every update so that two people editing the same row cannot overwrite each other.
    version      BIGINT       NOT NULL,
    CONSTRAINT pk_employees PRIMARY KEY (id),
    CONSTRAINT uk_employees_email UNIQUE (email),
    CONSTRAINT fk_employees_manager FOREIGN KEY (manager_id) REFERENCES employees (id),
    CONSTRAINT ck_employees_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX ix_employees_department ON employees (department);

-- Login data is kept apart from the employee's profile, so reading employees never loads a password
-- hash. The login name is the employee's email, stored only in employees.
CREATE TABLE user_accounts (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id   BIGINT       NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    version       BIGINT       NOT NULL,
    CONSTRAINT pk_user_accounts PRIMARY KEY (id),
    -- UNIQUE makes the relationship one-to-one: an employee has at most one login.
    CONSTRAINT uk_user_accounts_employee UNIQUE (employee_id),
    CONSTRAINT fk_user_accounts_employee FOREIGN KEY (employee_id) REFERENCES employees (id),
    CONSTRAINT ck_user_accounts_role CHECK (role IN ('EMPLOYEE', 'MANAGER', 'ADMIN'))
);

CREATE TABLE leave_balances (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    employee_id BIGINT      NOT NULL,
    leave_type  VARCHAR(20) NOT NULL,
    leave_year  INT         NOT NULL,
    total_days  INT         NOT NULL,
    used_days   INT         NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    version     BIGINT      NOT NULL,
    CONSTRAINT pk_leave_balances PRIMARY KEY (id),
    CONSTRAINT uk_leave_balances_employee_type_year UNIQUE (employee_id, leave_type, leave_year),
    CONSTRAINT fk_leave_balances_employee FOREIGN KEY (employee_id) REFERENCES employees (id),
    CONSTRAINT ck_leave_balances_type CHECK (leave_type IN ('CASUAL', 'SICK', 'EARNED')),
    -- A balance can never be overdrawn, nor have more days given back than were taken.
    CONSTRAINT ck_leave_balances_days CHECK (used_days >= 0 AND used_days <= total_days)
);

CREATE TABLE leave_requests (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id      BIGINT       NOT NULL,
    leave_type       VARCHAR(20)  NOT NULL,
    start_date       DATE         NOT NULL,
    end_date         DATE         NOT NULL,
    -- Days counted when the request was made, so the same number is deducted and given back later.
    working_days     INT          NOT NULL,
    reason           VARCHAR(500) NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    -- Who approved or rejected the request, when and why. All NULL while it is undecided.
    decided_by_id    BIGINT,
    decided_at       DATETIME(6),
    decision_comment VARCHAR(500),
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    version          BIGINT       NOT NULL,
    CONSTRAINT pk_leave_requests PRIMARY KEY (id),
    CONSTRAINT fk_leave_requests_employee FOREIGN KEY (employee_id) REFERENCES employees (id),
    CONSTRAINT fk_leave_requests_decided_by FOREIGN KEY (decided_by_id) REFERENCES employees (id),
    CONSTRAINT ck_leave_requests_type CHECK (leave_type IN ('CASUAL', 'SICK', 'EARNED')),
    CONSTRAINT ck_leave_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_leave_requests_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_leave_requests_days CHECK (working_days > 0)
);

-- For the overlap check and an employee's own list; the second is for lists filtered by status.
CREATE INDEX ix_leave_requests_employee_dates ON leave_requests (employee_id, start_date, end_date);
CREATE INDEX ix_leave_requests_status ON leave_requests (status);
