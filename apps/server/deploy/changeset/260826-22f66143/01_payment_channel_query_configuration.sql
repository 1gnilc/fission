-- BEGIN PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION PREFLIGHT
-- The target schema narrows the four existing execution values to 512
-- characters. Emit every incompatible row before the first persistent DDL.
CREATE TEMPORARY TABLE payment_channel_query_migration_issue (
    issue_type varchar(64) NOT NULL,
    source_id varchar(191) NOT NULL,
    detail varchar(1000) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO payment_channel_query_migration_issue (
    issue_type, source_id, detail
)
SELECT 'COLLECTION_ENDPOINT_TOO_LONG', CAST(id AS char),
       CAST(CHAR_LENGTH(collection_endpoint) AS char)
FROM nv_payment_channel
WHERE CHAR_LENGTH(collection_endpoint) > 512;

INSERT INTO payment_channel_query_migration_issue (
    issue_type, source_id, detail
)
SELECT 'COLLECTION_SECRET_TOO_LONG', CAST(id AS char),
       CAST(CHAR_LENGTH(collection_secret) AS char)
FROM nv_payment_channel
WHERE CHAR_LENGTH(collection_secret) > 512;

INSERT INTO payment_channel_query_migration_issue (
    issue_type, source_id, detail
)
SELECT 'TRANSFER_ENDPOINT_TOO_LONG', CAST(id AS char),
       CAST(CHAR_LENGTH(transfer_endpoint) AS char)
FROM nv_payment_channel
WHERE CHAR_LENGTH(transfer_endpoint) > 512;

INSERT INTO payment_channel_query_migration_issue (
    issue_type, source_id, detail
)
SELECT 'TRANSFER_SECRET_TOO_LONG', CAST(id AS char),
       CAST(CHAR_LENGTH(transfer_secret) AS char)
FROM nv_payment_channel
WHERE CHAR_LENGTH(transfer_secret) > 512;

SELECT issue_type, source_id, detail
FROM payment_channel_query_migration_issue
ORDER BY issue_type, source_id;

CREATE TEMPORARY TABLE payment_channel_query_migration_gate (
    issue_count bigint NOT NULL,
    CONSTRAINT ck_payment_channel_query_migration_gate CHECK (issue_count = 0)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO payment_channel_query_migration_gate (issue_count)
SELECT COUNT(*) FROM payment_channel_query_migration_issue;

DROP TEMPORARY TABLE payment_channel_query_migration_gate;
DROP TEMPORARY TABLE payment_channel_query_migration_issue;
-- END PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION PREFLIGHT

-- BEGIN PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION
ALTER TABLE nv_payment_channel
    MODIFY COLUMN collection_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Collection Endpoint',
    MODIFY COLUMN collection_secret varchar(512) NOT NULL
        COMMENT 'Collection Secret',
    MODIFY COLUMN transfer_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Transfer Endpoint',
    MODIFY COLUMN transfer_secret varchar(512) NOT NULL
        COMMENT 'Transfer Secret',
    ADD COLUMN collection_order_query_endpoint varchar(512)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Collection Order Query Endpoint' AFTER transfer_secret,
    ADD COLUMN collection_order_query_secret varchar(512) DEFAULT NULL
        COMMENT 'Collection Order Query Secret'
        AFTER collection_order_query_endpoint,
    ADD COLUMN transfer_order_query_endpoint varchar(512)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Transfer Order Query Endpoint'
        AFTER collection_order_query_secret,
    ADD COLUMN transfer_order_query_secret varchar(512) DEFAULT NULL
        COMMENT 'Transfer Order Query Secret'
        AFTER transfer_order_query_endpoint,
    ADD COLUMN mch_balance_query_endpoint varchar(512)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Mch Balance Query Endpoint'
        AFTER transfer_order_query_secret,
    ADD COLUMN mch_balance_query_secret varchar(512) DEFAULT NULL
        COMMENT 'Mch Balance Query Secret'
        AFTER mch_balance_query_endpoint,
    ADD COLUMN priority int NOT NULL DEFAULT '0'
        COMMENT 'Payment Channel Priority' AFTER mch_balance_query_secret,
    ADD CONSTRAINT ck_payment_channel_collection_order_query CHECK (
        (collection_order_query_endpoint IS NULL
            AND collection_order_query_secret IS NULL)
        OR (collection_order_query_endpoint IS NOT NULL
            AND collection_order_query_secret IS NOT NULL)
    ),
    ADD CONSTRAINT ck_payment_channel_transfer_order_query CHECK (
        (transfer_order_query_endpoint IS NULL
            AND transfer_order_query_secret IS NULL)
        OR (transfer_order_query_endpoint IS NOT NULL
            AND transfer_order_query_secret IS NOT NULL)
    ),
    ADD CONSTRAINT ck_payment_channel_mch_balance_query CHECK (
        (mch_balance_query_endpoint IS NULL
            AND mch_balance_query_secret IS NULL)
        OR (mch_balance_query_endpoint IS NOT NULL
            AND mch_balance_query_secret IS NOT NULL)
    ),
    ADD CONSTRAINT ck_payment_channel_priority CHECK (priority >= 0);
-- END PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION
