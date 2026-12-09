-- KidsCorner CS runs every day except holidays but only Anjali works it, so her weekly off
-- could never be covered. Mohit (floater, Pod Gamma) becomes the backup.
INSERT INTO
    assignments (
        employee_id,
        process_id,
        is_primary
    )
VALUES (20, 17, 0);