-- Requires 01_payment_channel_query_configuration.sql and
-- 02_payment_provider_bank_code.sql, all based on 22f661437d0bfe82dd09e53f1af31bc388dc9730.
-- This changeset is intentionally one-shot and non-idempotent.

SET NAMES utf8mb4;

ALTER TABLE nv_customer
    MODIFY balance decimal(23,6) NOT NULL DEFAULT '0.000000'
        COMMENT '可用 NGN 余额',
    MODIFY deposit_total decimal(23,6) NOT NULL DEFAULT '0.000000'
        COMMENT '累计已付 Deposit Principal',
    MODIFY withdraw_total decimal(23,6) NOT NULL DEFAULT '0.000000'
        COMMENT '累计已付 Withdrawal 金额';

ALTER TABLE nv_customer_ledger
    DROP INDEX uk_customer_type_ref,
    MODIFY amount decimal(23,6) NOT NULL COMMENT '正数变动金额',
    MODIFY balance_before decimal(23,6) NOT NULL COMMENT '变动前可用余额',
    MODIFY balance_after decimal(23,6) NOT NULL COMMENT '变动后可用余额';

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    MODIFY provider_channel_code varchar(191)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Provider Channel Code',
    ADD COLUMN app_id varchar(191)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Provider App ID' AFTER mch_id,
    MODIFY available_balance decimal(23,6) DEFAULT NULL
        COMMENT '最近一次成功查询的 Mch Available Balance',
    ADD UNIQUE KEY uk_payment_channel_provider_app (provider, app_id),
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay')
    ),
    ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
        (provider = 'shpay' AND provider_channel_code IS NULL
            AND app_id IS NOT NULL)
        OR (provider <> 'shpay' AND provider_channel_code IS NOT NULL
            AND app_id IS NULL)
    );

ALTER TABLE nv_deposit_amount_option
    MODIFY amount decimal(23,6) NOT NULL COMMENT 'Deposit Principal',
    MODIFY gift decimal(23,6) NOT NULL DEFAULT '0.000000'
        COMMENT 'Deposit Gift';

ALTER TABLE nv_deposit
    DROP CHECK ck_deposit_credit,
    MODIFY principal decimal(23,6) NOT NULL COMMENT 'Deposit Principal 快照',
    MODIFY gift decimal(23,6) NOT NULL COMMENT 'Deposit Gift 快照',
    ADD COLUMN paid_amount decimal(23,6) NOT NULL DEFAULT '0.000000'
        COMMENT '累计已应用 Collection 金额' AFTER gift,
    ADD CONSTRAINT ck_deposit_paid_amount CHECK (paid_amount >= 0);

UPDATE nv_deposit
SET paid_amount = principal
WHERE status = 'PAID';

ALTER TABLE nv_deposit
    DROP COLUMN credit;

ALTER TABLE nv_payment_transaction
    DROP CHECK ck_payment_transaction_provider,
    DROP CHECK ck_payment_snapshot,
    MODIFY amount decimal(23,6) NOT NULL COMMENT 'Payment Transaction Amount',
    ADD COLUMN app_id varchar(191) DEFAULT NULL
        COMMENT 'Provider App ID snapshot' AFTER provider_channel_code,
    ADD CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN (
            'nekpay', 'watchpay', 'suppay', 'shpay'
        )
    ),
    ADD CONSTRAINT ck_payment_snapshot CHECK (
        (
            payment_channel_id IS NULL AND provider IS NULL
            AND provider_channel_code IS NULL AND app_id IS NULL
            AND mch_id IS NULL AND endpoint IS NULL AND secret IS NULL
        ) OR (
            payment_channel_id IS NOT NULL AND provider IS NOT NULL
            AND mch_id IS NOT NULL AND endpoint IS NOT NULL
            AND secret IS NOT NULL
        )
    ),
    ADD CONSTRAINT ck_payment_snapshot_provider_configuration CHECK (
        provider IS NULL
        OR (provider = 'shpay' AND provider_channel_code IS NULL
            AND app_id IS NOT NULL)
        OR (provider <> 'shpay' AND provider_channel_code IS NOT NULL
            AND app_id IS NULL)
    );

ALTER TABLE nv_payment_provider_bank_code
    DROP CHECK ck_payment_provider_bank_code_provider,
    ADD CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay')
    );

ALTER TABLE nv_withdrawal_amount_option
    DROP CHECK ck_withdrawal_amount_option,
    MODIFY amount decimal(23,6) NOT NULL
        COMMENT '预定义 Withdrawal amount',
    ADD CONSTRAINT ck_withdrawal_amount_option CHECK (
        amount > 0 AND amount = TRUNCATE(amount, 0)
    );

ALTER TABLE nv_withdrawal
    DROP CHECK ck_withdrawal_amount,
    DROP CHECK ck_withdrawal_fee,
    DROP CHECK ck_withdrawal_net,
    MODIFY amount decimal(23,6) NOT NULL COMMENT 'Requested amount',
    MODIFY fee decimal(23,6) NOT NULL COMMENT 'Fee snapshot',
    MODIFY net_amount decimal(23,6) NOT NULL
        COMMENT 'Withdrawal Net Amount snapshot',
    ADD CONSTRAINT ck_withdrawal_amount CHECK (
        amount > 0 AND amount = TRUNCATE(amount, 0)
    ),
    ADD CONSTRAINT ck_withdrawal_fee CHECK (
        fee >= 0 AND fee = TRUNCATE(fee, 0)
    ),
    ADD CONSTRAINT ck_withdrawal_net CHECK (
        net_amount > 0 AND net_amount = amount - fee
            AND net_amount = TRUNCATE(net_amount, 0)
    );

ALTER TABLE nv_product
    MODIFY amount decimal(23,6) NOT NULL;

ALTER TABLE nv_customer_product_order
    MODIFY amount decimal(23,6) NOT NULL,
    MODIFY earned_amount decimal(23,6) NOT NULL DEFAULT '0.000000',
    MODIFY earning_balance decimal(23,6) NOT NULL DEFAULT '0.000000',
    MODIFY last_earning decimal(23,6) NOT NULL DEFAULT '0.000000';

ALTER TABLE nv_customer_product_ledger
    MODIFY amount decimal(23,6) NOT NULL;

CREATE TABLE nv_payment_sub_transaction (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Sub-Transaction ID',
    create_time datetime(6) NOT NULL COMMENT '应用时间（UTC）',
    transaction_no varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Transaction Number',
    payment_type varchar(16) DEFAULT NULL
        COMMENT 'INITIAL、REPEAT；Transfer 为空',
    outcome varchar(16) NOT NULL COMMENT 'SUCCEEDED 或 FAILED',
    payment_no varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
        DEFAULT NULL COMMENT 'Provider Payment Number',
    amount decimal(23,6) NOT NULL COMMENT '实际支付或 Transfer 金额',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_sub_transaction_payment_no
        (transaction_no, payment_no),
    KEY idx_payment_sub_transaction_created
        (transaction_no, create_time, id),
    CONSTRAINT ck_payment_sub_transaction_type CHECK (
        payment_type IS NULL OR payment_type IN ('INITIAL', 'REPEAT')
    ),
    CONSTRAINT ck_payment_sub_transaction_outcome CHECK (
        outcome IN ('SUCCEEDED', 'FAILED')
    ),
    CONSTRAINT ck_payment_sub_transaction_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Payment Sub-Transaction';

INSERT INTO nv_payment_sub_transaction (
    create_time, transaction_no, payment_type, outcome, payment_no, amount
)
SELECT COALESCE(transaction_record.completion_time, deposit.paid_time,
                transaction_record.create_time),
       transaction_record.transaction_no,
       'INITIAL',
       'SUCCEEDED',
       transaction_record.provider_transaction_no,
       deposit.principal
FROM nv_payment_transaction transaction_record
JOIN nv_deposit deposit
  ON transaction_record.type = 'DEPOSIT'
 AND transaction_record.ref_id = deposit.id
WHERE transaction_record.operation = 'COLLECTION'
  AND transaction_record.status = 'COMPLETED'
  AND deposit.status = 'PAID';

INSERT INTO nv_payment_sub_transaction (
    create_time, transaction_no, payment_type, outcome, payment_no, amount
)
SELECT COALESCE(transaction_record.completion_time,
                transaction_record.create_time),
       transaction_record.transaction_no,
       NULL,
       CASE transaction_record.status
           WHEN 'COMPLETED' THEN 'SUCCEEDED'
           ELSE 'FAILED'
       END,
       transaction_record.provider_transaction_no,
       transaction_record.amount
FROM nv_payment_transaction transaction_record
WHERE transaction_record.operation = 'TRANSFER'
  AND transaction_record.status IN ('COMPLETED', 'FAILED');

ALTER TABLE nv_provider_callback_log
    DROP CHECK ck_provider_callback_result,
    ADD COLUMN payment_sub_transaction_id bigint DEFAULT NULL
        COMMENT 'Payment Sub-Transaction database ID'
        AFTER payment_transaction_id,
    ADD KEY idx_callback_sub_transaction (payment_sub_transaction_id);

UPDATE nv_provider_callback_log callback_log
JOIN nv_payment_sub_transaction sub_transaction
  ON sub_transaction.transaction_no = callback_log.transaction_no
SET callback_log.payment_sub_transaction_id = sub_transaction.id
WHERE callback_log.result IN (
    'APPLIED', 'DUPLICATE', 'OUTCOME_CONFLICT'
);

UPDATE nv_provider_callback_log
SET result = 'CONFLICT'
WHERE result = 'OUTCOME_CONFLICT';

ALTER TABLE nv_provider_callback_log
    ADD CONSTRAINT ck_provider_callback_result CHECK (
        result IN (
            'APPLIED', 'RECORDED', 'DUPLICATE', 'INVALID',
            'CONFLICT', 'PROCESSING_FAILED'
        )
    );

UPDATE nv_customer_ledger ledger
JOIN nv_payment_transaction transaction_record
  ON transaction_record.type = 'DEPOSIT'
 AND transaction_record.transaction_no = ledger.ref
SET ledger.ref = CAST(transaction_record.ref_id AS CHAR)
WHERE ledger.type IN (
    'DEPOSIT', 'DEPOSIT_GIFT',
    'REFERRAL_LEVEL_REWARD', 'REFERRAL_TIER_REWARD'
);
