-- =====================================================================
-- V2 : Sample data  (32 employees, 20 brands, 5 pods, 30 processes)
-- Insert order respects foreign keys.
-- Assumptions (document these in the README):
--   * Pod leads are "player-coaches": they are employees who also work.
--   * "Floater" employees have only BACKUP assignments (is_primary = 0).
--   * Public holidays are editable from the UI; moving festivals are not seeded.
-- =====================================================================

-- 1. PODS (lead set after employees exist) ------------------------------
INSERT INTO
    pods (id, name)
VALUES (1, 'Pod Alpha'),
    (2, 'Pod Beta'),
    (3, 'Pod Gamma'),
    (4, 'Pod Delta'),
    (5, 'Pod Epsilon');

-- 2. EMPLOYEES (32) -----------------------------------------------------
INSERT INTO
    employees (
        id,
        name,
        email,
        pod_id,
        preferred_weekly_off
    )
VALUES (
        1,
        'Riya Sharma',
        'riya.sharma@example.com',
        1,
        'MONDAY'
    ),
    (
        2,
        'Aman Verma',
        'aman.verma@example.com',
        1,
        'MONDAY'
    ),
    (
        3,
        'Neha Kapoor',
        'neha.kapoor@example.com',
        1,
        'SUNDAY'
    ),
    (
        4,
        'Karan Mehta',
        'karan.mehta@example.com',
        1,
        'SUNDAY'
    ),
    (
        5,
        'Ananya Reddy',
        'ananya.reddy@example.com',
        1,
        'WEDNESDAY'
    ),
    (
        6,
        'Kabir Anand',
        'kabir.anand@example.com',
        1,
        'SATURDAY'
    ),
    (
        7,
        'Rajat Kulkarni',
        'rajat.kulkarni@example.com',
        1,
        'TUESDAY'
    ),
    (
        8,
        'Sana Khan',
        'sana.khan@example.com',
        2,
        'SUNDAY'
    ),
    (
        9,
        'Rohit Patil',
        'rohit.patil@example.com',
        2,
        'WEDNESDAY'
    ),
    (
        10,
        'Priya Nair',
        'priya.nair@example.com',
        2,
        'FRIDAY'
    ),
    (
        11,
        'Pooja Menon',
        'pooja.menon@example.com',
        2,
        'MONDAY'
    ),
    (
        12,
        'Harsh Vora',
        'harsh.vora@example.com',
        2,
        'THURSDAY'
    ),
    (
        13,
        'Zoya Sheikh',
        'zoya.sheikh@example.com',
        2,
        'SUNDAY'
    ),
    (
        14,
        'Arjun Rao',
        'arjun.rao@example.com',
        3,
        'SATURDAY'
    ),
    (
        15,
        'Vikram Singh',
        'vikram.singh@example.com',
        3,
        'THURSDAY'
    ),
    (
        16,
        'Meera Joshi',
        'meera.joshi@example.com',
        3,
        'MONDAY'
    ),
    (
        17,
        'Tanvi Desai',
        'tanvi.desai@example.com',
        3,
        'TUESDAY'
    ),
    (
        18,
        'Nikhil Bansal',
        'nikhil.bansal@example.com',
        3,
        'FRIDAY'
    ),
    (
        19,
        'Simran Kaur',
        'simran.kaur@example.com',
        3,
        'WEDNESDAY'
    ),
    (
        20,
        'Mohit Chawla',
        'mohit.chawla@example.com',
        3,
        'SATURDAY'
    ),
    (
        21,
        'Isha Gupta',
        'isha.gupta@example.com',
        4,
        'SUNDAY'
    ),
    (
        22,
        'Dev Malhotra',
        'dev.malhotra@example.com',
        4,
        'TUESDAY'
    ),
    (
        23,
        'Yash Thakur',
        'yash.thakur@example.com',
        4,
        'MONDAY'
    ),
    (
        24,
        'Divya Pillai',
        'divya.pillai@example.com',
        4,
        'THURSDAY'
    ),
    (
        25,
        'Manav Saxena',
        'manav.saxena@example.com',
        4,
        'FRIDAY'
    ),
    (
        26,
        'Nisha Patel',
        'nisha.patel@example.com',
        4,
        'WEDNESDAY'
    ),
    (
        27,
        'Rahul Bhatt',
        'rahul.bhatt@example.com',
        5,
        'SUNDAY'
    ),
    (
        28,
        'Kavya Rao',
        'kavya.rao@example.com',
        5,
        'TUESDAY'
    ),
    (
        29,
        'Sameer Qureshi',
        'sameer.qureshi@example.com',
        5,
        'SATURDAY'
    ),
    (
        30,
        'Anjali Gill',
        'anjali.gill@example.com',
        5,
        'MONDAY'
    ),
    (
        31,
        'Farhan Ali',
        'farhan.ali@example.com',
        5,
        'WEDNESDAY'
    ),
    (
        32,
        'Lakshmi Iyer',
        'lakshmi.iyer@example.com',
        5,
        'FRIDAY'
    );

-- 3. POD LEADS ----------------------------------------------------------
UPDATE pods SET lead_employee_id = 3 WHERE id = 1;
-- Neha Kapoor
UPDATE pods SET lead_employee_id = 9 WHERE id = 2;
-- Rohit Patil
UPDATE pods SET lead_employee_id = 15 WHERE id = 3;
-- Vikram Singh
UPDATE pods SET lead_employee_id = 21 WHERE id = 4;
-- Isha Gupta
UPDATE pods SET lead_employee_id = 27 WHERE id = 5;
-- Rahul Bhatt

-- 4. BRANDS (20: 16 single-resource, 4 multi-employee) ------------------
INSERT INTO
    brands (id, name)
VALUES (1, 'GlowSkin'),
    (2, 'UrbanWear'),
    (3, 'QuickKart'),
    (4, 'NutriBox'),
    (5, 'PetPal'),
    (6, 'FitGear'),
    (7, 'Bloom'),
    (8, 'Lumo'),
    (9, 'HomeNest'),
    (10, 'StyleHub'),
    (11, 'KidsCorner'),
    (12, 'Zenith Tea'),
    (13, 'BookNook'),
    (14, 'AquaPure'),
    (15, 'SpiceRoute'),
    (16, 'TechTonic'),
    (17, 'CraftCorner'),
    (18, 'PureBlend'),
    (19, 'UrbanBrew'),
    (20, 'TrailMate');

-- 5. PROCESSES (operating calendar + minimum staff) ---------------------
--   (id, brand_id, type, calendar_type, min_weekday, min_sunday, min_holiday)
INSERT INTO
    processes (
        id,
        brand_id,
        type,
        calendar_type,
        min_staff_weekday,
        min_staff_sunday,
        min_staff_holiday
    )
VALUES (
        1,
        1,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        2,
        2,
        'CS',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        3,
        2,
        'NDR',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        4,
        3,
        'CS',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        5,
        4,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        6,
        4,
        'ACC',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        7,
        5,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        8,
        6,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        9,
        6,
        'NDR',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        10,
        7,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        11,
        7,
        'ACC',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        12,
        7,
        'NDR',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        13,
        8,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        14,
        8,
        'ACC',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        15,
        9,
        'CS',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        16,
        10,
        'CS',
        'ALL_365',
        2,
        1,
        1
    ), -- shared process: needs 2 people on weekdays
    (
        17,
        11,
        'CS',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        18,
        11,
        'ACC',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        19,
        11,
        'NDR',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        20,
        12,
        'CS',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        21,
        13,
        'CS',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        22,
        14,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        23,
        14,
        'NDR',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        24,
        15,
        'CS',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        25,
        16,
        'CS',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        26,
        16,
        'ACC',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        27,
        17,
        'CS',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    ),
    (
        28,
        18,
        'CS',
        'ALL_365',
        1,
        1,
        1
    ),
    (
        29,
        19,
        'CS',
        'EXCEPT_HOLIDAYS',
        1,
        1,
        0
    ),
    (
        30,
        20,
        'CS',
        'EXCEPT_SUN_HOLIDAYS',
        1,
        0,
        0
    );

-- 6. ASSIGNMENTS --------------------------------------------------------
--   (employee_id, process_id, is_primary)   is_primary = 0 -> backup
INSERT INTO
    assignments (
        employee_id,
        process_id,
        is_primary
    )
VALUES
    -- Pod Alpha
    (1, 1, 1), -- Riya: sole resource of GlowSkin
    (2, 2, 1),
    (2, 1, 0), -- Aman: UrbanWear CS, backup GlowSkin CS
    (3, 2, 1), -- Neha: UrbanWear CS (shares with Aman)
    (4, 3, 1), -- Karan: UrbanWear NDR
    (5, 20, 1), -- Ananya: Zenith Tea
    (6, 21, 1), -- Kabir: BookNook
    (7, 1, 0),
    (7, 20, 0),
    (7, 21, 0),
    (7, 2, 0), -- Rajat: floater
    -- Pod Beta
    (8, 4, 1), -- Sana: QuickKart
    (9, 5, 1),
    (9, 6, 1), -- Rohit: NutriBox (all processes)
    (10, 7, 1), -- Priya: PetPal
    (11, 22, 1),
    (11, 23, 1), -- Pooja: AquaPure (all processes)
    (12, 24, 1), -- Harsh: SpiceRoute
    (13, 4, 0),
    (13, 5, 0),
    (13, 6, 0),
    (13, 7, 0),
    (13, 22, 0),
    (13, 23, 0),
    (13, 24, 0), -- Zoya: floater
    -- Pod Gamma
    (14, 8, 1),
    (14, 9, 1), -- Arjun: FitGear (all processes)
    (15, 10, 1), -- Vikram: Bloom CS
    (16, 11, 1), -- Meera: Bloom ACC
    (17, 12, 1), -- Tanvi: Bloom NDR
    (18, 25, 1),
    (18, 26, 1), -- Nikhil: TechTonic (all processes)
    (19, 27, 1), -- Simran: CraftCorner
    (20, 8, 0),
    (20, 9, 0),
    (20, 10, 0),
    (20, 25, 0),
    (20, 26, 0),
    (20, 27, 0), -- Mohit: floater
    -- Pod Delta
    (21, 13, 1),
    (21, 14, 1), -- Isha: Lumo (all processes)
    (22, 15, 1), -- Dev: HomeNest
    (23, 28, 1), -- Yash: PureBlend
    (24, 29, 1), -- Divya: UrbanBrew
    (25, 30, 1), -- Manav: TrailMate
    (26, 13, 0),
    (26, 14, 0),
    (26, 15, 0),
    (26, 28, 0),
    (26, 29, 0),
    (26, 30, 0), -- Nisha: floater
    -- Pod Epsilon
    (27, 16, 1),
    (28, 16, 1),
    (29, 16, 1), -- StyleHub CS shared by three
    (30, 17, 1), -- Anjali: KidsCorner CS
    (31, 18, 1), -- Farhan: KidsCorner ACC
    (32, 19, 1);
-- Lakshmi: KidsCorner NDR

-- 7. HOLIDAYS (fixed-date holidays; edit or add more from the UI) -------
INSERT INTO
    holidays (holiday_date, name)
VALUES ('2026-01-26', 'Republic Day'),
    (
        '2026-05-01',
        'Maharashtra Day'
    ),
    (
        '2026-08-15',
        'Independence Day'
    ),
    (
        '2026-10-02',
        'Gandhi Jayanti'
    ),
    ('2026-12-25', 'Christmas Day'),
    ('2027-01-26', 'Republic Day');

-- 8. LEAVES (December 2026) --------------------------------------------
-- The "change demo" leave (Riya, 14-16 Dec) is deliberately NOT seeded:
-- add it through the UI after generating the roster.
INSERT INTO
    leaves (
        employee_id,
        start_date,
        end_date,
        type,
        reason
    )
VALUES (
        10,
        '2026-12-07',
        '2026-12-08',
        'LEAVE',
        'Family function'
    ),
    (
        21,
        '2026-12-09',
        '2026-12-09',
        'COMP_OFF',
        'Worked on Sunday 29 Nov'
    ),
    (
        6,
        '2026-12-21',
        '2026-12-23',
        'LEAVE',
        'Personal'
    ),
    (
        12,
        '2026-12-28',
        '2026-12-28',
        'LEAVE',
        'Personal'
    );

-- 9. COVERAGE OVERRIDES -------------------------------------------------
INSERT INTO
    coverage_overrides (
        process_id,
        override_date,
        min_staff,
        reason
    )
VALUES (
        2,
        '2026-12-20',
        2,
        'Winter sale day'
    ),
    (
        16,
        '2026-12-24',
        3,
        'Christmas Eve sale - all hands'
    );