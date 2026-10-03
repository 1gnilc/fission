-- One-time payment upgrade from the inspected qint_0928 production copy (MySQL 8.0.37).
-- Schema baseline: 8304e724 / 8e56b0ba; the actual deployed application SHA is not recorded.
-- Release target: 4483672c (main on 2026-09-28).
-- Stop application writes and back up first. Select the production database in the client.
-- Run without mysql --force. DDL commits implicitly; stop on any failure.
-- This file replaces the intervening payment migrations for this inspected baseline.
-- Then run the bank-synchronize action, current 20_lottery.sql and role catalog,
-- in the order documented in 2026-09-28-qint-0928-baseline.md.
-- No account, balance, transaction snapshot, merchant secret or user-role assignment is reset.

SET NAMES utf8mb4;

-- Reject an older, partially upgraded or already upgraded affected schema
-- before the first persistent change. This table exists only in this session.
CREATE TEMPORARY TABLE qint_0928_upgrade_precondition (
    valid tinyint NOT NULL,
    CONSTRAINT ck_qint_0928_upgrade_baseline CHECK (valid = 1)
);
INSERT INTO qint_0928_upgrade_precondition (valid)
SELECT IF(
    DATABASE() IS NOT NULL
    AND NOT EXISTS (SELECT 1 FROM information_schema.tables
                     WHERE table_schema = DATABASE() AND table_name LIKE 'nv_lottery%')
    AND (SELECT COUNT(*) FROM information_schema.columns
          WHERE table_schema = DATABASE() AND table_name = 'nv_payment_channel'
            AND column_name = 'provider_channel_code'
            AND column_type = 'varchar(191)') = 1
    AND NOT EXISTS (SELECT 1 FROM information_schema.columns
                     WHERE table_schema = DATABASE() AND table_name = 'nv_payment_channel'
                       AND column_name IN ('collection_channel_code', 'transfer_channel_code'))
    AND (SELECT COUNT(*) FROM az_role WHERE built_in = 1 AND del = 0) = 30
    AND EXISTS (SELECT 1 FROM az_role
                 WHERE code = 'finance:payment-bank:manage' AND built_in = 1 AND del = 0)
    AND EXISTS (SELECT 1 FROM az_menu WHERE name = 'PaymentBank' AND type = 'menu' AND del = 0)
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
DROP TEMPORARY TABLE qint_0928_upgrade_precondition;

-- Duplicate the existing code before dropping it; keep SHPay NULL codes as NULL.
ALTER TABLE nv_payment_channel
    ADD COLUMN collection_channel_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Collection Channel Code' AFTER provider_channel_code,
    ADD COLUMN transfer_channel_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Transfer Channel Code' AFTER collection_channel_code;
UPDATE nv_payment_channel
SET collection_channel_code = provider_channel_code,
    transfer_channel_code = provider_channel_code;

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    DROP CHECK ck_payment_channel_provider_configuration,
    DROP CHECK ck_payment_channel_collection_order_query,
    DROP CHECK ck_payment_channel_transfer_order_query,
    DROP CHECK ck_payment_channel_mch_balance_query,
    DROP CHECK ck_payment_channel_bank_list_query,
    DROP INDEX uk_payment_channel_provider_code,
    DROP COLUMN provider_channel_code,
    DROP COLUMN collection_endpoint,
    DROP COLUMN transfer_endpoint,
    DROP COLUMN collection_order_query_endpoint,
    DROP COLUMN transfer_order_query_endpoint,
    DROP COLUMN mch_balance_query_endpoint,
    DROP COLUMN bank_list_query_endpoint,
    ADD UNIQUE KEY uk_payment_channel_provider_codes
        (provider, collection_channel_code, transfer_channel_code),
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay')
    ),
    ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
        (provider IN ('shpay', 'xingqiupay') AND collection_channel_code IS NULL
            AND transfer_channel_code IS NULL AND app_id IS NOT NULL)
        OR (provider NOT IN ('shpay', 'xingqiupay') AND collection_channel_code IS NOT NULL
            AND transfer_channel_code IS NOT NULL AND app_id IS NULL)
    );

ALTER TABLE nv_payment_transaction
    DROP CHECK ck_payment_transaction_provider,
    DROP CHECK ck_payment_snapshot_provider_configuration,
    ADD CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay')
    ),
    ADD CONSTRAINT ck_payment_snapshot_provider_configuration CHECK (
        provider IS NULL
        OR (provider IN ('shpay', 'xingqiupay') AND provider_channel_code IS NULL AND app_id IS NOT NULL)
        OR (provider NOT IN ('shpay', 'xingqiupay') AND provider_channel_code IS NOT NULL AND app_id IS NULL)
    );

ALTER TABLE nv_payment_provider_bank_code
    DROP CHECK ck_payment_provider_bank_code_provider,
    ADD CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay')
    );
