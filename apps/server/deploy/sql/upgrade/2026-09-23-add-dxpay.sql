-- Run after the XingQiuPay and Provider-owned endpoint upgrades.
-- Expands only Provider constraints. Does not create merchants, credentials or bank mappings.
-- MySQL DDL commits implicitly. Do not use mysql --force.
SET NAMES utf8mb4;

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay')
    );

ALTER TABLE nv_payment_transaction
    DROP CHECK ck_payment_transaction_provider,
    ADD CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay')
    );

ALTER TABLE nv_payment_provider_bank_code
    DROP CHECK ck_payment_provider_bank_code_provider,
    ADD CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay')
    );
