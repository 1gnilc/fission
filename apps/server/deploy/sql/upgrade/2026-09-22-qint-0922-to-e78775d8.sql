-- One-time upgrade from the inspected qint_0922 production copy (MySQL 8.0.37).
-- Database baseline: 8304e724 / 8e56b0ba (identical deployment SQL).
-- No deployment SHA is recorded in the database; these are schema-compatible
-- reference commits, not proof of the exact application build deployed.
-- Target: e78775d8f59ef09cca49999aa7060a5825517fe4.
-- Stop application writes and back up first. Select the database in the client.
-- Execute with mysql without --force. DDL commits implicitly; on failure, stop
-- and inspect the error/backup instead of rerunning or skipping statements.
-- Replaces the two 2026-09-18 upgrades for this baseline; do not run both paths.
-- Does not rerun KakaPay/contact repair or bank synchronization initialization.
-- Preserves every row, independent secret and Payment Transaction snapshot.

SET NAMES utf8mb4;

-- Reject an older, partially upgraded or already upgraded affected schema
-- before the first persistent change. This table exists only in this session.
CREATE TEMPORARY TABLE qint_0922_upgrade_precondition (
    valid tinyint NOT NULL,
    CONSTRAINT ck_qint_0922_upgrade_baseline CHECK (valid = 1)
);
INSERT INTO qint_0922_upgrade_precondition (valid)
SELECT IF(
    DATABASE() IS NOT NULL
    AND (SELECT COUNT(*) FROM information_schema.columns
          WHERE table_schema = DATABASE() AND table_name = 'nv_payment_channel'
            AND column_name IN (
                'collection_endpoint', 'transfer_endpoint',
                'collection_order_query_endpoint', 'transfer_order_query_endpoint',
                'mch_balance_query_endpoint', 'bank_list_query_endpoint',
                'collection_secret', 'transfer_secret',
                'collection_order_query_secret', 'transfer_order_query_secret',
                'mch_balance_query_secret', 'bank_list_query_secret'
            ) AND column_type = 'varchar(512)') = 12
    AND (SELECT COUNT(*) FROM information_schema.columns
          WHERE table_schema = DATABASE()
            AND ((table_name = 'nv_withdrawal_account'
                  AND column_name IN ('dial_code', 'phone') AND is_nullable = 'NO')
              OR (table_name = 'nv_withdrawal'
                  AND column_name IN ('recipient_dial_code', 'recipient_phone'))
              OR (table_name = 'nv_withdrawal_recipient_change_log'
                  AND column_name IN ('before_dial_code', 'before_phone', 'after_dial_code', 'after_phone')))) = 8
    AND (SELECT COUNT(*) FROM information_schema.table_constraints t
          JOIN information_schema.check_constraints c
            ON c.constraint_schema = t.constraint_schema AND c.constraint_name = t.constraint_name
         WHERE t.table_schema = DATABASE() AND t.constraint_type = 'CHECK' AND t.enforced = 'YES'
           AND ((t.table_name = 'nv_payment_channel' AND t.constraint_name = 'ck_payment_channel_provider')
             OR (t.table_name = 'nv_payment_transaction' AND t.constraint_name = 'ck_payment_transaction_provider')
             OR (t.table_name = 'nv_payment_provider_bank_code' AND t.constraint_name = 'ck_payment_provider_bank_code_provider'))
           AND c.check_clause LIKE '%kakapay%' AND c.check_clause NOT LIKE '%xingqiupay%') = 3
    AND (SELECT COUNT(*) FROM information_schema.table_constraints t
          JOIN information_schema.check_constraints c
            ON c.constraint_schema = t.constraint_schema AND c.constraint_name = t.constraint_name
         WHERE t.table_schema = DATABASE() AND t.constraint_type = 'CHECK' AND t.enforced = 'YES'
           AND ((t.table_name = 'nv_payment_channel' AND t.constraint_name = 'ck_payment_channel_provider_configuration')
             OR (t.table_name = 'nv_payment_transaction' AND t.constraint_name = 'ck_payment_snapshot_provider_configuration'))
           AND c.check_clause LIKE '%shpay%' AND c.check_clause NOT LIKE '%xingqiupay%') = 2
    AND (SELECT COUNT(*) FROM information_schema.table_constraints
          WHERE table_schema = DATABASE() AND table_name = 'nv_payment_channel'
            AND constraint_type = 'CHECK' AND enforced = 'YES'
            AND constraint_name IN (
                'ck_payment_channel_collection_order_query', 'ck_payment_channel_transfer_order_query',
                'ck_payment_channel_mch_balance_query', 'ck_payment_channel_bank_list_query'
            )) = 4,
    1, 0
);
DROP TEMPORARY TABLE qint_0922_upgrade_precondition;

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    DROP CHECK ck_payment_channel_provider_configuration,
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay')
    ),
    ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
        (provider IN ('shpay', 'xingqiupay') AND provider_channel_code IS NULL AND app_id IS NOT NULL)
        OR (provider NOT IN ('shpay', 'xingqiupay') AND provider_channel_code IS NOT NULL AND app_id IS NULL)
    ),
    DROP CHECK ck_payment_channel_collection_order_query,
    DROP CHECK ck_payment_channel_transfer_order_query,
    DROP CHECK ck_payment_channel_mch_balance_query,
    DROP CHECK ck_payment_channel_bank_list_query,
    DROP COLUMN collection_endpoint,
    DROP COLUMN transfer_endpoint,
    DROP COLUMN collection_order_query_endpoint,
    DROP COLUMN transfer_order_query_endpoint,
    DROP COLUMN mch_balance_query_endpoint,
    DROP COLUMN bank_list_query_endpoint;

ALTER TABLE nv_payment_transaction
    DROP CHECK ck_payment_transaction_provider,
    DROP CHECK ck_payment_snapshot_provider_configuration,
    ADD CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay')
    ),
    ADD CONSTRAINT ck_payment_snapshot_provider_configuration CHECK (
        provider IS NULL
        OR (provider IN ('shpay', 'xingqiupay') AND provider_channel_code IS NULL AND app_id IS NOT NULL)
        OR (provider NOT IN ('shpay', 'xingqiupay') AND provider_channel_code IS NOT NULL AND app_id IS NULL)
    );

ALTER TABLE nv_payment_provider_bank_code
    DROP CHECK ck_payment_provider_bank_code_provider,
    ADD CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay')
    );
