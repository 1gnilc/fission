-- KakaPay and Withdrawal contact upgrade from the inspected qint_0917 production copy.
-- Baseline: MySQL 8.0.37, inspected 2026-09-17; 972 saved accounts:
-- 537 valid contacts to backfill, 435 invalid accounts to remove (counts are advisory).
-- ONE-TIME script. Stop application writes, back up, and select the target database
-- via the mysql client. Do not use --force. MySQL DDL commits implicitly.
-- Re-running, or applying after either earlier standalone KakaPay/contact script,
-- fails the precondition before persistent writes; do not bypass it.
-- Customer identities, balances, historical withdrawals, payment records, bank data,
-- roles, and merchant configuration remain unchanged. Historical contact fields stay NULL.

SET NAMES utf8mb4;

-- This guard checks the affected baseline before the first persistent alteration.
CREATE TEMPORARY TABLE qint_0917_upgrade_precondition (
    valid tinyint NOT NULL,
    CONSTRAINT ck_qint_0917_upgrade_baseline CHECK (valid = 1)
);
INSERT INTO qint_0917_upgrade_precondition (valid)
SELECT IF(
    DATABASE() IS NOT NULL
    AND (SELECT COUNT(*) FROM information_schema.tables
          WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'
            AND table_name IN ('nv_customer', 'nv_withdrawal_account', 'nv_withdrawal',
                               'nv_withdrawal_recipient_change_log', 'nv_payment_channel',
                               'nv_payment_transaction', 'nv_payment_provider_bank_code')) = 7
    AND (SELECT COUNT(*) FROM information_schema.columns
          WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
            AND column_name IN ('dial_code', 'phone') AND is_nullable = 'NO') = 2
    AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE()
           AND ((table_name = 'nv_withdrawal_account' AND column_name IN ('dial_code', 'phone'))
             OR (table_name = 'nv_withdrawal' AND column_name IN ('recipient_dial_code', 'recipient_phone'))
             OR (table_name = 'nv_withdrawal_recipient_change_log'
                 AND column_name IN ('before_dial_code', 'before_phone', 'after_dial_code', 'after_phone')))
    )
    AND (SELECT COUNT(*) FROM information_schema.table_constraints t
          JOIN information_schema.check_constraints c
            ON c.constraint_schema = t.constraint_schema AND c.constraint_name = t.constraint_name
         WHERE t.table_schema = DATABASE() AND t.constraint_type = 'CHECK'
           AND ((t.table_name = 'nv_payment_channel' AND t.constraint_name = 'ck_payment_channel_provider')
             OR (t.table_name = 'nv_payment_transaction' AND t.constraint_name = 'ck_payment_transaction_provider')
             OR (t.table_name = 'nv_payment_provider_bank_code' AND t.constraint_name = 'ck_payment_provider_bank_code_provider'))
           AND c.check_clause NOT LIKE '%kakapay%') = 3
    AND NOT EXISTS (
        SELECT 1 FROM nv_withdrawal_account a
        LEFT JOIN nv_customer c ON c.id = a.customer_id WHERE c.id IS NULL
    ), 1, 0
);
DROP TEMPORARY TABLE qint_0917_upgrade_precondition;

-- Preview the effect using aggregate counts only; no phone numbers are printed.
SELECT COUNT(*) AS accounts_before,
       SUM(BINARY c.dial_code = BINARY '234'
           AND CHAR_LENGTH(c.phone) = 10
           AND REGEXP_LIKE(c.phone, '^[0-9]{10}$', 'c')) AS accounts_to_backfill,
       SUM(NOT (BINARY c.dial_code = BINARY '234'
                AND CHAR_LENGTH(c.phone) = 10
                AND REGEXP_LIKE(c.phone, '^[0-9]{10}$', 'c'))) AS accounts_to_remove
  FROM nv_withdrawal_account a JOIN nv_customer c ON c.id = a.customer_id;

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay')
    );

ALTER TABLE nv_payment_transaction
    DROP CHECK ck_payment_transaction_provider,
    ADD CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN (
            'nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay'
        )
    );

ALTER TABLE nv_payment_provider_bank_code
    DROP CHECK ck_payment_provider_bank_code_provider,
    ADD CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay')
    );

ALTER TABLE nv_withdrawal_account
    ADD COLUMN dial_code varchar(4) DEFAULT NULL
        COMMENT 'Withdrawal contact Country Calling Code' AFTER account_holder,
    ADD COLUMN phone varchar(15) DEFAULT NULL
        COMMENT 'Withdrawal contact national phone' AFTER dial_code;

ALTER TABLE nv_withdrawal
    ADD COLUMN recipient_dial_code varchar(4) DEFAULT NULL
        COMMENT 'Recipient Country Calling Code snapshot' AFTER account_holder,
    ADD COLUMN recipient_phone varchar(15) DEFAULT NULL
        COMMENT 'Recipient national phone snapshot' AFTER recipient_dial_code;

ALTER TABLE nv_withdrawal_recipient_change_log
    ADD COLUMN before_dial_code varchar(4) DEFAULT NULL AFTER before_account_holder,
    ADD COLUMN before_phone varchar(15) DEFAULT NULL AFTER before_dial_code,
    ADD COLUMN after_dial_code varchar(4) DEFAULT NULL AFTER after_account_holder,
    ADD COLUMN after_phone varchar(15) DEFAULT NULL AFTER after_dial_code;

START TRANSACTION;

UPDATE nv_withdrawal_account a
  JOIN nv_customer c ON c.id = a.customer_id
   SET a.dial_code = c.dial_code,
       a.phone = c.phone,
       a.update_time = UTC_TIMESTAMP(6)
 WHERE BINARY c.dial_code = BINARY '234'
   AND CHAR_LENGTH(c.phone) = 10
   AND REGEXP_LIKE(c.phone, '^[0-9]{10}$', 'c');

-- An invalid Customer contact removes the single saved account, allowing Customer re-binding.
DELETE a FROM nv_withdrawal_account a
  JOIN nv_customer c ON c.id = a.customer_id
 WHERE NOT (BINARY c.dial_code = BINARY '234'
            AND CHAR_LENGTH(c.phone) = 10
            AND REGEXP_LIKE(c.phone, '^[0-9]{10}$', 'c'));

COMMIT;

ALTER TABLE nv_withdrawal_account
    MODIFY COLUMN dial_code varchar(4) NOT NULL
        COMMENT 'Withdrawal contact Country Calling Code',
    MODIFY COLUMN phone varchar(15) NOT NULL
        COMMENT 'Withdrawal contact national phone';

SELECT COUNT(*) AS accounts_after,
       SUM(NOT (BINARY dial_code = BINARY '234' AND CHAR_LENGTH(phone) = 10
                AND REGEXP_LIKE(phone, '^[0-9]{10}$', 'c'))) AS invalid_contacts_after
  FROM nv_withdrawal_account;
