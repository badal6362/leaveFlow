-- LeaveFlow 2.0 Database Upgrade Migration

-- 1. Add Concurrency Versioning and Cancellation Columns to leave_requests
ALTER TABLE leave_requests
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS cancelled_by BIGINT NULL,
    ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP NULL,
    ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(500) NULL;

-- Add Foreign Key for cancelled_by
ALTER TABLE leave_requests
    ADD CONSTRAINT fk_leave_request_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users (id) ON DELETE SET NULL;

-- 2. Add Concurrency Versioning to leave_balances
ALTER TABLE leave_balances
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- 3. Create Audit Events Table
CREATE TABLE IF NOT EXISTS audit_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL UNIQUE,
    actor_email VARCHAR(120) NOT NULL,
    actor_role VARCHAR(30) NOT NULL,
    action_type VARCHAR(30) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id BIGINT NOT NULL,
    description VARCHAR(1000) NOT NULL,
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_audit_actor (actor_email),
    INDEX idx_audit_action (action_type),
    INDEX idx_audit_entity (entity_type, entity_id),
    INDEX idx_audit_timestamp (timestamp)
);

-- 4. Create In-App Notifications Table
CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    message VARCHAR(500) NOT NULL,
    link_url VARCHAR(255) NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_recipient FOREIGN KEY (recipient_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_notification_recipient (recipient_id),
    INDEX idx_notification_read (recipient_id, is_read),
    INDEX idx_notification_created (created_at)
);

-- 5. Create Leave Policies Table
CREATE TABLE IF NOT EXISTS leave_policies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    leave_type VARCHAR(30) NOT NULL UNIQUE,
    default_allocated_days INT NOT NULL,
    exclude_weekends BOOLEAN NOT NULL DEFAULT FALSE,
    max_consecutive_days INT NULL,
    description VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);
