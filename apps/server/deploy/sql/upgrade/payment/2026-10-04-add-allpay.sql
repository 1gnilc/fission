-- Run after 2026-09-24-split-payment-channel-codes.sql with application writes stopped.
-- Preserves channel settings and transaction snapshots; creates no merchant or bank data.
SET NAMES utf8mb4;

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay', 'allpay')
    ),
    DROP CHECK ck_payment_channel_provider_configuration,
    ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
        (provider IN ('shpay', 'xingqiupay') AND collection_channel_code IS NULL AND transfer_channel_code IS NULL
            AND app_id IS NOT NULL)
        OR (provider = 'allpay' AND collection_channel_code IS NULL AND transfer_channel_code IS NULL
            AND app_id IS NULL)
        OR (provider NOT IN ('shpay', 'xingqiupay', 'allpay') AND collection_channel_code IS NOT NULL AND transfer_channel_code IS NOT NULL
            AND app_id IS NULL)
    );

ALTER TABLE nv_payment_transaction
    DROP CHECK ck_payment_transaction_provider,
    ADD CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay', 'allpay')
    ),
    DROP CHECK ck_payment_snapshot_provider_configuration,
    ADD CONSTRAINT ck_payment_snapshot_provider_configuration CHECK (
        provider IS NULL
        OR (provider IN ('shpay', 'xingqiupay') AND provider_channel_code IS NULL
            AND app_id IS NOT NULL)
        OR (provider = 'allpay' AND provider_channel_code IS NULL AND app_id IS NULL)
        OR (provider NOT IN ('shpay', 'xingqiupay', 'allpay') AND provider_channel_code IS NOT NULL
            AND app_id IS NULL)
    );

ALTER TABLE nv_payment_provider_bank_code
    DROP CHECK ck_payment_provider_bank_code_provider,
    ADD CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay', 'allpay')
    );

SET @allpay_index_sql = IF(
    EXISTS(SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = 'nv_payment_channel'
            AND index_name = 'uk_payment_channel_allpay_mch'),
    'SELECT 1',
    'ALTER TABLE nv_payment_channel ADD UNIQUE KEY uk_payment_channel_allpay_mch ((CASE WHEN provider = ''allpay'' THEN mch_id ELSE NULL END))'
);
PREPARE allpay_index_statement FROM @allpay_index_sql;
EXECUTE allpay_index_statement;
DEALLOCATE PREPARE allpay_index_statement;
