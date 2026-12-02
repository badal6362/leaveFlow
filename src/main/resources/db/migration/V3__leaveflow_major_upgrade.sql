-- LeaveFlow 3.0 Major Project Upgrade Migration

-- 1. Add employee details and manager hierarchy to users
ALTER TABLE users
    ADD COLUMN employee_code VARCHAR(30) NULL UNIQUE,
    ADD COLUMN department VARCHAR(60) NULL,
    ADD COLUMN job_title VARCHAR(80) NULL,
    ADD COLUMN phone VARCHAR(30) NULL,
    ADD COLUMN manager_id BIGINT NULL;

ALTER TABLE users
    ADD CONSTRAINT fk_users_manager FOREIGN KEY (manager_id) REFERENCES users (id) ON DELETE SET NULL;

-- 2. Add holiday exclusion to leave policies
ALTER TABLE leave_policies
    ADD COLUMN exclude_holidays BOOLEAN NOT NULL DEFAULT FALSE;

-- 3. Create Company Holidays Table
CREATE TABLE IF NOT EXISTS holidays (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    holiday_date DATE NOT NULL UNIQUE,
    description VARCHAR(255) NULL,
    optional_holiday BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_holiday_date (holiday_date),
    INDEX idx_holiday_active (active)
);
