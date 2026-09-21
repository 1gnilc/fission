-- Run after the KakaPay, bank synchronization and XingQiuPay upgrades.
-- Provider code owns all new request destinations. Independent secrets remain unchanged.
-- Transaction endpoint snapshots remain unchanged, including unfinished attempts.
-- MySQL DDL commits implicitly; back up first and do not use mysql --force.
SET NAMES utf8mb4;

ALTER TABLE nv_payment_channel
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
