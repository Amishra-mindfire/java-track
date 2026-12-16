-- One-time MySQL setup for the Leave Management API. Run it as root:
--   mysql -u root -p -e "source database/setup.sql"
--
-- It creates the empty database and the user the application logs in with. The tables are not
-- created here: Flyway does that from src/main/resources/db/migration when the application starts.

-- utf8mb4 stores every Unicode character; the _ci collation makes comparisons ignore upper/lower case.
CREATE DATABASE IF NOT EXISTS leave_management
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- MySQL invents a strong password and prints it once, in the "generated password" column. Save it in
-- the DB_PASSWORD environment variable. This way no password is ever written in this file.
CREATE USER IF NOT EXISTS 'leave_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;

-- Only the rights the application needs, and only on its own database: rows for normal work, tables
-- for Flyway's migrations. A leaked password cannot be used to reach other databases or users.
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES
    ON leave_management.* TO 'leave_app'@'localhost';

-- If the password is lost, generate a new one with:
--   ALTER USER 'leave_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
