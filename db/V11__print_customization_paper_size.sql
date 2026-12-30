-- Print Customization: store the thermal paper width per GROUP_ID.
--
-- Simple script: no stored procedure, no DELIMITER. Safe to re-run.
-- Select the database first (so DATABASE() is not NULL), then run the whole
-- script. The application keeps working before this runs (the DAO detects the
-- missing column and behaves as before), but the selected 3in/4in value is only
-- persisted after the column exists.

-- 1) Add PAPER_SIZE when it is missing.
SET @pc_sql = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'BLOOMBUDDY_PRINT_CUSTOMIZATION'
          AND COLUMN_NAME = 'PAPER_SIZE'
    ),
    'ALTER TABLE BLOOMBUDDY_PRINT_CUSTOMIZATION ADD COLUMN PAPER_SIZE VARCHAR(10) NULL COMMENT ''3in or 4in'' AFTER MOBILE_NUMBERS',
    'DO 0'
);
PREPARE pc_stmt FROM @pc_sql;
EXECUTE pc_stmt;
DEALLOCATE PREPARE pc_stmt;

-- 2) Existing group rows keep the historical 3-inch behaviour.
UPDATE BLOOMBUDDY_PRINT_CUSTOMIZATION
SET PAPER_SIZE = '3in'
WHERE PAPER_SIZE IS NULL;

-- 3) Verify.
SHOW COLUMNS FROM BLOOMBUDDY_PRINT_CUSTOMIZATION LIKE 'PAPER_SIZE';
