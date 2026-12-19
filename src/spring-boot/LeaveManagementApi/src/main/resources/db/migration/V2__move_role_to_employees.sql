-- Moves the role from user_accounts to employees.
--
-- Lists of employees show each person's role. Read from user_accounts, that would need one more query
-- per row; on employees it comes with the row. The role also describes the person's position in the
-- company, while user_accounts is now only about logging in.
--
-- V1 is not edited, because databases that already ran it would no longer match it.

ALTER TABLE employees ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'EMPLOYEE';

-- Keep the role of anyone who already has a login.
UPDATE employees e
SET role = (SELECT u.role FROM user_accounts u WHERE u.employee_id = e.id)
WHERE EXISTS (SELECT 1 FROM user_accounts u WHERE u.employee_id = e.id);

-- The default was needed only to fill existing rows; from now on the application always sets the role.
ALTER TABLE employees ALTER COLUMN role DROP DEFAULT;
ALTER TABLE employees ADD CONSTRAINT ck_employees_role CHECK (role IN ('EMPLOYEE', 'MANAGER', 'ADMIN'));

-- MySQL does not drop a column while a CHECK constraint still uses it.
ALTER TABLE user_accounts DROP CONSTRAINT ck_user_accounts_role;
ALTER TABLE user_accounts DROP COLUMN role;
