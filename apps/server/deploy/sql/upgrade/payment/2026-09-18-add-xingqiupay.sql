-- Run after the KakaPay and payment-bank synchronization upgrades.
-- Expands Provider constraints only; preserves all existing rows and credentials.
-- MySQL DDL commits implicitly. Do not use mysql --force.
SET NAMES utf8mb4;

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    DROP CHECK ck_payment_channel_provider_configuration,
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay')
    ),
    ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
        (provider IN ('shpay', 'xingqiupay') AND provider_channel_code IS NULL AND app_id IS NOT NULL)
        OR (provider NOT IN ('shpay', 'xingqiupay') AND provider_channel_code IS NOT NULL AND app_id IS NULL)
    );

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
