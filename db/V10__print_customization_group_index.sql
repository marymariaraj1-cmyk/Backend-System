-- Print Customization: unique per GROUP_ID only (shared by every client in a group).
-- Simple script: no stored procedure, no DELIMITER. Safe to re-run.
-- Select the database first (so DATABASE() is not NULL), then run the whole script.
--
-- Optional pre-check (must return 0 rows):
--   SELECT GROUP_ID, COUNT(*) FROM BLOOMBUDDY_PRINT_CUSTOMIZATION
--   GROUP BY GROUP_ID HAVING COUNT(*) > 1;

-- 1) Drop any UNIQUE (CLIENT_ID, GROUP_ID) index, whatever its actual name is.
SET @pc_sql = (
    SELECT CONCAT('ALTER TABLE BLOOMBUDDY_PRINT_CUSTOMIZATION DROP INDEX `', INDEX_NAME, '`')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'BLOOMBUDDY_PRINT_CUSTOMIZATION'
      AND NON_UNIQUE = 0
      AND INDEX_NAME <> 'PRIMARY'
    GROUP BY INDEX_NAME
    HAVING GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) = 'CLIENT_ID,GROUP_ID'
    LIMIT 1
);
SET @pc_sql = IFNULL(@pc_sql, 'DO 0');
PREPARE pc_stmt FROM @pc_sql;
EXECUTE pc_stmt;
DEALLOCATE PREPARE pc_stmt;

-- 2) Drop the redundant non-unique GROUP_ID index (the unique key covers it).
SET @pc_sql = (
    SELECT CONCAT('ALTER TABLE BLOOMBUDDY_PRINT_CUSTOMIZATION DROP INDEX `', INDEX_NAME, '`')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'BLOOMBUDDY_PRINT_CUSTOMIZATION'
      AND NON_UNIQUE = 1
      AND COLUMN_NAME = 'GROUP_ID'
      AND INDEX_NAME <> 'PRIMARY'
    LIMIT 1
);
SET @pc_sql = IFNULL(@pc_sql, 'DO 0');
PREPARE pc_stmt FROM @pc_sql;
EXECUTE pc_stmt;
DEALLOCATE PREPARE pc_stmt;

-- 3) Add UK_PRINTCUST_GROUP (GROUP_ID) if a single-column unique GROUP_ID key is absent.
SET @pc_has_group_unique = (
    SELECT COUNT(*) FROM (
        SELECT INDEX_NAME
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'BLOOMBUDDY_PRINT_CUSTOMIZATION'
          AND NON_UNIQUE = 0
          AND INDEX_NAME <> 'PRIMARY'
        GROUP BY INDEX_NAME
        HAVING COUNT(*) = 1 AND MAX(COLUMN_NAME) = 'GROUP_ID'
    ) pc_group_unique
);

-- Remove a stale index that may already occupy the target name.
SET @pc_sql = IF(
    @pc_has_group_unique = 0 AND EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'BLOOMBUDDY_PRINT_CUSTOMIZATION'
          AND INDEX_NAME = 'UK_PRINTCUST_GROUP'
    ),
    'ALTER TABLE BLOOMBUDDY_PRINT_CUSTOMIZATION DROP INDEX UK_PRINTCUST_GROUP',
    'DO 0'
);
PREPARE pc_stmt FROM @pc_sql;
EXECUTE pc_stmt;
DEALLOCATE PREPARE pc_stmt;

SET @pc_sql = IF(
    @pc_has_group_unique = 0,
    'ALTER TABLE BLOOMBUDDY_PRINT_CUSTOMIZATION ADD UNIQUE KEY UK_PRINTCUST_GROUP (GROUP_ID)',
    'DO 0'
);
PREPARE pc_stmt FROM @pc_sql;
EXECUTE pc_stmt;
DEALLOCATE PREPARE pc_stmt;

-- 4) Verify.
SHOW INDEX FROM BLOOMBUDDY_PRINT_CUSTOMIZATION;
