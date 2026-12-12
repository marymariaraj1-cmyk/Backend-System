-- Print Customization - reference create script for a FRESH database.
--
-- IMPORTANT:
--   * Do NOT run this on an environment where BLOOMBUDDY_PRINT_CUSTOMIZATION
--     already exists. Use db/V10__print_customization_group_index.sql and
--     db/V11__print_customization_paper_size.sql there.
--   * Configuration is group-specific: one row per GROUP_ID, shared by every
--     client in that group. UK_PRINTCUST_GROUP (GROUP_ID) enforces that.
--   * CLIENT_ID stays NOT NULL and records the client that created the group
--     row; IDX_PRINTCUST_CLIENT keeps client lifecycle/cascade lookups fast.
--   * IDX_PRINTCUST_GROUP is intentionally absent: the unique key already
--     covers GROUP_ID.

SET NAMES utf8mb4;

CREATE TABLE BLOOMBUDDY_PRINT_CUSTOMIZATION (
    PRINTCUSTOMIZATION_ID VARCHAR(60)  NOT NULL,
    CLIENT_ID             BIGINT       NOT NULL,
    GROUP_ID              BIGINT       NOT NULL,
    UPDATED_BY            VARCHAR(100) NULL,
    UPDATED_DATE          DATETIME     NULL,
    CREATED_BY            VARCHAR(100) NULL,
    CREATED_DATE          DATETIME     NULL,
    CLIENT_USERNAME       VARCHAR(50)  NULL,

    RELIGION_LOGO         VARCHAR(20)  NULL COMMENT 'CHRISTIAN  HINDU  MUSLIM',
    RELIGION_SENTENCE     VARCHAR(1000) NULL,
    SHOP_LOGO_TEXT        VARCHAR(10)  NULL,
    SHOP_LOGO_COLOR       VARCHAR(10)  NULL,
    SHOP_NAME             VARCHAR(1000) NULL,
    SHOP_ADDRESS          VARCHAR(1000) NULL,
    SHOP_DISTRICT         VARCHAR(100) NULL,
    SHOP_STATE            VARCHAR(100) NULL,
    MOBILE_NUMBERS        VARCHAR(255) NULL COMMENT 'Separated by  e.g. 9876543210  9123456780',
    PAPER_SIZE            VARCHAR(10)  NULL COMMENT '3in or 4in',

    PRIMARY KEY (PRINTCUSTOMIZATION_ID),
    UNIQUE KEY UK_PRINTCUST_GROUP (GROUP_ID),
    KEY IDX_PRINTCUST_CLIENT (CLIENT_ID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
