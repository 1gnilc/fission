-- Run once while all application writers are stopped; MySQL DDL implicitly commits.
-- Run money-preflight first. Any nonzero sub-cent history needs a separate data decision.
DELIMITER //
CREATE PROCEDURE migrate_money_to_cents()
BEGIN
    IF EXISTS (SELECT 1 FROM nv_customer WHERE balance <> TRUNCATE(balance, 2) OR ABS(balance) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer WHERE deposit_total <> TRUNCATE(deposit_total, 2) OR ABS(deposit_total) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer WHERE withdraw_total <> TRUNCATE(withdraw_total, 2) OR ABS(withdraw_total) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_ledger WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_ledger WHERE balance_before <> TRUNCATE(balance_before, 2) OR ABS(balance_before) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_ledger WHERE balance_after <> TRUNCATE(balance_after, 2) OR ABS(balance_after) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_deposit_amount_option WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_deposit_amount_option WHERE gift <> TRUNCATE(gift, 2) OR ABS(gift) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_deposit WHERE principal <> TRUNCATE(principal, 2) OR ABS(principal) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_deposit WHERE gift <> TRUNCATE(gift, 2) OR ABS(gift) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_deposit WHERE paid_amount <> TRUNCATE(paid_amount, 2) OR ABS(paid_amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_payment_transaction WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_payment_sub_transaction WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_withdrawal_amount_option WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_withdrawal WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_withdrawal WHERE fee <> TRUNCATE(fee, 2) OR ABS(fee) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_withdrawal WHERE net_amount <> TRUNCATE(net_amount, 2) OR ABS(net_amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_product WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_product_order WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_product_order WHERE earned_amount <> TRUNCATE(earned_amount, 2) OR ABS(earned_amount) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_product_order WHERE earning_balance <> TRUNCATE(earning_balance, 2) OR ABS(earning_balance) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_product_order WHERE last_earning <> TRUNCATE(last_earning, 2) OR ABS(last_earning) > 99999999999999999.99)
        OR EXISTS (SELECT 1 FROM nv_customer_product_ledger WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Lossless money migration blocked; run money-preflight.sql';
    END IF;
    ALTER TABLE nv_payment_sub_transaction ADD COLUMN provider_amount decimal(23,6) NULL COMMENT '原始外部付款金额';
    UPDATE nv_payment_sub_transaction SET provider_amount = amount;
    ALTER TABLE nv_payment_sub_transaction MODIFY provider_amount decimal(23,6) NOT NULL COMMENT '原始外部付款金额',
        DROP CHECK ck_payment_sub_transaction_amount,
        ADD CONSTRAINT ck_payment_sub_transaction_amount CHECK (
            amount > 0 OR (amount = 0 AND payment_type IS NOT NULL
                AND payment_type IN ('INITIAL', 'REPEAT') AND outcome = 'SUCCEEDED')),
        ADD CONSTRAINT ck_payment_sub_transaction_provider_amount CHECK (provider_amount > 0);
    ALTER TABLE nv_customer
        MODIFY balance decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT '可用 NGN 余额',
        MODIFY deposit_total decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT '累计已付 Deposit Principal',
        MODIFY withdraw_total decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT '累计已付 Withdrawal 金额';
    ALTER TABLE nv_customer_ledger
        MODIFY amount decimal(19,2) NOT NULL COMMENT '正数变动金额',
        MODIFY balance_before decimal(19,2) NOT NULL COMMENT '变动前可用余额',
        MODIFY balance_after decimal(19,2) NOT NULL COMMENT '变动后可用余额';
    ALTER TABLE nv_deposit_amount_option
        MODIFY amount decimal(19,2) NOT NULL COMMENT 'Deposit Principal',
        MODIFY gift decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT 'Deposit Gift';
    ALTER TABLE nv_deposit
        MODIFY principal decimal(19,2) NOT NULL COMMENT 'Deposit Principal 快照',
        MODIFY gift decimal(19,2) NOT NULL COMMENT 'Deposit Gift 快照',
        MODIFY paid_amount decimal(19,2) NOT NULL DEFAULT '0.00';
    ALTER TABLE nv_payment_transaction
        MODIFY amount decimal(19,2) NOT NULL COMMENT 'Payment Transaction Amount';
    ALTER TABLE nv_payment_sub_transaction
        MODIFY amount decimal(19,2) NOT NULL COMMENT '平台入账或 Transfer 金额';
    ALTER TABLE nv_withdrawal_amount_option
        MODIFY amount decimal(19,2) NOT NULL COMMENT '预定义 Withdrawal amount';
    ALTER TABLE nv_withdrawal
        MODIFY amount decimal(19,2) NOT NULL COMMENT 'Requested amount',
        MODIFY fee decimal(19,2) NOT NULL COMMENT 'Fee snapshot',
        MODIFY net_amount decimal(19,2) NOT NULL COMMENT 'Withdrawal Net Amount snapshot';
    ALTER TABLE nv_product
        MODIFY amount decimal(19,2) NOT NULL;
    ALTER TABLE nv_customer_product_order
        MODIFY amount decimal(19,2) NOT NULL,
        MODIFY earned_amount decimal(19,2) NOT NULL DEFAULT 0.00,
        MODIFY earning_balance decimal(19,2) NOT NULL DEFAULT 0.00,
        MODIFY last_earning decimal(19,2) NOT NULL DEFAULT 0.00;
    ALTER TABLE nv_customer_product_ledger
        MODIFY amount decimal(19,2) NOT NULL;
END//
DELIMITER ;
CALL migrate_money_to_cents();
DROP PROCEDURE migrate_money_to_cents;
