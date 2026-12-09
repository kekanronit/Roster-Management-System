-- Smart Roster Management System : MySQL 8 schema
-- Placed in db/migration so Flyway runs it automatically on startup.

-- 1. PODS (lead FK is added after employees exists: circular reference)
CREATE TABLE pods (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  name             VARCHAR(100) NOT NULL UNIQUE,
  lead_employee_id BIGINT NULL
) ENGINE=InnoDB;

-- 2. EMPLOYEES
CREATE TABLE employees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(150) NULL,
    pod_id BIGINT NULL,
    preferred_weekly_off ENUM(
        'MONDAY',
        'TUESDAY',
        'WEDNESDAY',
        'THURSDAY',
        'FRIDAY',
        'SATURDAY',
        'SUNDAY'
    ) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_emp_pod FOREIGN KEY (pod_id) REFERENCES pods (id) ON DELETE SET NULL
) ENGINE=InnoDB;

ALTER TABLE pods
ADD CONSTRAINT fk_pod_lead FOREIGN KEY (lead_employee_id) REFERENCES employees (id) ON DELETE SET NULL;

-- 3. BRANDS
CREATE TABLE brands (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

-- 4. PROCESSES (the brand's OPERATING CALENDAR and minimum coverage live here)
CREATE TABLE processes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    brand_id BIGINT NOT NULL,
    type ENUM(
        'CS',
        'ACC',
        'NDR',
        'RETENTION',
        'OTHER'
    ) NOT NULL,
    calendar_type ENUM(
        'ALL_365',
        'EXCEPT_HOLIDAYS',
        'EXCEPT_SUN_HOLIDAYS'
    ) NOT NULL,
    min_staff_weekday INT NOT NULL DEFAULT 1,
    min_staff_sunday INT NOT NULL DEFAULT 1,
    min_staff_holiday INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_proc_brand FOREIGN KEY (brand_id) REFERENCES brands (id) ON DELETE CASCADE,
    CONSTRAINT uq_brand_process UNIQUE (brand_id, type),
    CONSTRAINT chk_min_staff CHECK (
        min_staff_weekday >= 0
        AND min_staff_sunday >= 0
        AND min_staff_holiday >= 0
    )
) ENGINE=InnoDB;

-- 5. ASSIGNMENTS (many-to-many: employee <-> process)
CREATE TABLE assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    process_id BIGINT NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT TRUE, -- FALSE = backup resource
    CONSTRAINT fk_asg_emp FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE,
    CONSTRAINT fk_asg_proc FOREIGN KEY (process_id) REFERENCES processes (id) ON DELETE CASCADE,
    CONSTRAINT uq_emp_process UNIQUE (employee_id, process_id)
) ENGINE=InnoDB;

-- 6. HOLIDAYS
CREATE TABLE holidays (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    holiday_date DATE NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL
) ENGINE=InnoDB;

-- 7. LEAVES (planned leave and comp-off, stored as date ranges)
CREATE TABLE leaves (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    type ENUM('LEAVE', 'COMP_OFF') NOT NULL,
    reason VARCHAR(255) NULL,
    CONSTRAINT fk_leave_emp FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE,
    CONSTRAINT chk_leave_dates CHECK (end_date >= start_date),
    INDEX idx_leave_emp_dates (
        employee_id,
        start_date,
        end_date
    )
) ENGINE=InnoDB;

-- 8. COVERAGE OVERRIDES (special days, e.g. a sale day needing 2 people)
CREATE TABLE coverage_overrides (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    process_id BIGINT NOT NULL,
    override_date DATE NOT NULL,
    min_staff INT NOT NULL,
    reason VARCHAR(255) NULL,
    CONSTRAINT fk_ovr_proc FOREIGN KEY (process_id) REFERENCES processes (id) ON DELETE CASCADE,
    CONSTRAINT uq_proc_date UNIQUE (process_id, override_date)
) ENGINE=InnoDB;

-- 9. ROSTERS (one per month, draft -> approved -> published)
CREATE TABLE rosters (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    roster_year INT NOT NULL,
    roster_month INT NOT NULL,
    status ENUM(
        'DRAFT',
        'APPROVED',
        'PUBLISHED'
    ) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_roster_month UNIQUE (roster_year, roster_month),
    CONSTRAINT chk_month CHECK (roster_month BETWEEN 1 AND 12)
) ENGINE=InnoDB;

-- 10. ROSTER ENTRIES (one row per employee per day = the actual roster)
CREATE TABLE roster_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    roster_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    entry_date DATE NOT NULL,
    status ENUM(
        'WORK',
        'OFF',
        'LEAVE',
        'HOLIDAY',
        'COMP_OFF'
    ) NOT NULL,
    is_manual_edit BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_entry_roster FOREIGN KEY (roster_id) REFERENCES rosters (id) ON DELETE CASCADE,
    CONSTRAINT fk_entry_emp FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE,
    CONSTRAINT uq_entry UNIQUE (
        roster_id,
        employee_id,
        entry_date
    ),
    INDEX idx_entry_date (roster_id, entry_date)
) ENGINE=InnoDB;

-- 11. COVER ASSIGNMENTS (a backup covering a process on one specific day)
-- Added for change handling: "Aman covers GlowSkin CS on 15 Dec".
CREATE TABLE cover_assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    roster_id BIGINT NOT NULL,
    process_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    cover_date DATE NOT NULL,
    note VARCHAR(255) NULL,
    CONSTRAINT fk_cover_roster FOREIGN KEY (roster_id) REFERENCES rosters (id) ON DELETE CASCADE,
    CONSTRAINT fk_cover_proc FOREIGN KEY (process_id) REFERENCES processes (id) ON DELETE CASCADE,
    CONSTRAINT fk_cover_emp FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE,
    CONSTRAINT uq_cover UNIQUE (
        roster_id,
        process_id,
        employee_id,
        cover_date
    )
) ENGINE=InnoDB;