-- ONE-TIME live migration: assign existing data to a group (group sharing).
--
-- Run manually (no Flyway configured). NOT idempotent for the final ALTER:
-- run the whole file once, after taking a backup, e.g.
--   mysqldump -u root -p bloombuddy > /root/bloombuddy_before_group_backfill.sql
--
-- Why this is needed:
--   The group-sharing WAR scopes every query by GROUP_ID and blocks users
--   whose CLIENT_MASTER.GROUP_ID is 0/NULL. Before this migration:
--     - BLOOMBUDDY_GROUP_MASTER is empty
--     - every BLOOMBUDDY_* row has GROUP_ID = 0
--     - all 3 clients have GROUP_ID = 0
--   All real data currently belongs to CLIENT_ID = 1. This script puts every
--   client and every row into one shared group so the data stays visible.
--
-- If you want each client isolated instead, stop before section 2 and create
-- one group per client, then update each table WHERE CLIENT_ID = <client>.

START TRANSACTION;

-- 1) Create the shared group (reuses it if the name already exists).
INSERT INTO BLOOMBUDDY_GROUP_MASTER (GROUP_NAME)
SELECT 'Default Group' FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM BLOOMBUDDY_GROUP_MASTER WHERE GROUP_NAME = 'Default Group'
);

SET @gid = (
    SELECT GROUP_ID FROM BLOOMBUDDY_GROUP_MASTER
    WHERE GROUP_NAME = 'Default Group' ORDER BY GROUP_ID LIMIT 1
);

-- 2) Commission config is UNIQUE per group, so collapse the duplicates first.
--    Keeps the newest row per GROUP_ID (the one with the highest id).
DELETE c1 FROM BLOOMBUDDY_FARMER_COMMISSION_PERCENTAGE c1
JOIN BLOOMBUDDY_FARMER_COMMISSION_PERCENTAGE c2
  ON c1.GROUP_ID = c2.GROUP_ID
 AND c1.COMMISSION_CONFIG_ID < c2.COMMISSION_CONFIG_ID;

-- 3) Backfill every group-scoped table.
UPDATE BLOOMBUDDY_BAG_COUNT_CONFIG             SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_BUYER_LEDGER                 SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_BUYER_MASTER                 SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_BUYER_OPENING_BALANCE        SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_BUYER_TRANSACTION            SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_CLIENT_ENTITY_SEQUENCE       SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_CLIENT_REPORT                SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_CLIENT_SLOT_SEQUENCE         SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_DAILY_CASH_BOOK              SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_DAILY_CASH_BOOK_DETAIL       SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_FARMER_COMMISSION_PERCENTAGE SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_FARMER_LEDGER                SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_FARMER_MASTER                SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_FARMER_OPENING_BALANCE       SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_FARMER_TRANSACTION           SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_FLOWER_MASTER                SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_FLOWER_PRICE_CONFIG          SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_SALES                        SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_SALES_TOTALSUMMARY           SET GROUP_ID = @gid WHERE GROUP_ID = 0;
UPDATE BLOOMBUDDY_CLIENT_MASTER                SET GROUP_ID = @gid WHERE GROUP_ID = 0;

COMMIT;

-- 4) One commission row per group now exists, so the unique key can be added.
--    This is the statement that failed with error 1062 before the dedupe.
ALTER TABLE BLOOMBUDDY_FARMER_COMMISSION_PERCENTAGE
    DROP INDEX UK_CLIENT_COMMISSION,
    ADD UNIQUE KEY UK_GROUP_COMMISSION (GROUP_ID);

-- 5) Verify: group id, clients, and no leftovers at GROUP_ID = 0.
SELECT * FROM BLOOMBUDDY_GROUP_MASTER;
SELECT CLIENT_ID, CLIENT_USERNAME, GROUP_ID FROM BLOOMBUDDY_CLIENT_MASTER ORDER BY CLIENT_ID;
SELECT COMMISSION_CONFIG_ID, CLIENT_ID, GROUP_ID, COMMISSION_PERCENT
FROM BLOOMBUDDY_FARMER_COMMISSION_PERCENTAGE;
SELECT COUNT(*) AS farmers_in_group FROM BLOOMBUDDY_FARMER_MASTER WHERE GROUP_ID = @gid;
SELECT COUNT(*) AS sales_in_group   FROM BLOOMBUDDY_SALES          WHERE GROUP_ID = @gid;
