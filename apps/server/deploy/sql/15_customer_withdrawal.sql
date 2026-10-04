-- Payment banks, Withdrawal Accounts, amount options, requests, and settings.
-- Depends on scripts 01 through 14.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_payment_bank (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Bank ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    name varchar(100) NOT NULL COMMENT 'Bank Name',
    symbol varchar(400) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Bank Name 删除 ASCII 空格并按 Locale.ROOT 大写后的唯一标识',
    enabled tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否可用于新 Withdrawal',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_bank_symbol (symbol),
    KEY idx_payment_bank_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Payment Bank';

CREATE TABLE IF NOT EXISTS nv_payment_provider_bank_code (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Provider Bank Code ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    payment_bank_id bigint NOT NULL COMMENT 'Payment Bank ID',
    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Provider',
    bank_code varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Provider-specific Bank Code',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_provider_bank (payment_bank_id, provider),
    UNIQUE KEY uk_payment_provider_bank_code (provider, bank_code),
    KEY idx_payment_provider_bank_code_value (
        bank_code, payment_bank_id, provider
    ),
    CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay', 'allpay')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Payment Provider Bank Code';

CREATE TABLE IF NOT EXISTS nv_withdrawal_account (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal Account ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    payment_bank_id bigint NOT NULL COMMENT 'Payment Bank ID',
    account_holder varchar(100) NOT NULL COMMENT 'Account Holder',
    dial_code varchar(4) NOT NULL COMMENT 'Withdrawal contact Country Calling Code',
    phone varchar(15) NOT NULL COMMENT 'Withdrawal contact national phone',
    account_number varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '规范化 Account Number',
    PRIMARY KEY (id),
    UNIQUE KEY uk_withdrawal_account_customer (customer_id),
    UNIQUE KEY uk_withdrawal_account_identity (payment_bank_id, account_number),
    KEY idx_withdrawal_account_bank (payment_bank_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Customer Withdrawal Account';

CREATE TABLE IF NOT EXISTS nv_withdrawal_amount_option (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal Amount Option ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    amount decimal(23,6) NOT NULL COMMENT '预定义 Withdrawal amount',
    PRIMARY KEY (id),
    UNIQUE KEY uk_withdrawal_amount_option (amount),
    CONSTRAINT ck_withdrawal_amount_option CHECK (
        amount > 0 AND amount = TRUNCATE(amount, 0)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Withdrawal Amount Option';

CREATE TABLE IF NOT EXISTS nv_withdrawal (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal ID',
    create_time datetime(6) NOT NULL COMMENT '申请时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    payment_bank_id bigint NOT NULL COMMENT 'Payment Bank ID snapshot',
    account_holder varchar(100) NOT NULL COMMENT 'Account Holder snapshot',
    recipient_dial_code varchar(4) DEFAULT NULL COMMENT 'Recipient Country Calling Code snapshot',
    recipient_phone varchar(15) DEFAULT NULL COMMENT 'Recipient national phone snapshot',
    account_number varchar(191) NOT NULL COMMENT '完整 account number snapshot',
    bank_name varchar(100) NOT NULL COMMENT 'Bank Name snapshot',
    amount decimal(23,6) NOT NULL COMMENT 'Requested amount',
    fee decimal(23,6) NOT NULL COMMENT 'Fee snapshot',
    net_amount decimal(23,6) NOT NULL COMMENT 'Withdrawal Net Amount snapshot',
    status varchar(32) NOT NULL COMMENT
        'PENDING、APPROVED、TRANSFER_INITIATING、TRANSFERRING、TRANSFER_RETRY_PENDING、REJECTED、PAID 或 TRANSFER_FAILED',
    review_time datetime(6) DEFAULT NULL COMMENT '审核时间（UTC）',
    paid_time datetime(6) DEFAULT NULL COMMENT 'Transfer 完成时间（UTC）',
    rejection_reason varchar(500) DEFAULT NULL COMMENT '拒绝原因',
    remark varchar(500) DEFAULT NULL COMMENT 'Admin internal remark',
    termination_reason varchar(500) DEFAULT NULL
        COMMENT 'Admin 终止 Withdrawal 的不可变原因',
    PRIMARY KEY (id),
    KEY idx_withdrawal_customer_created (customer_id, create_time, id),
    KEY idx_withdrawal_status_created (status, create_time, id),
    KEY idx_withdrawal_paid_statistics (status, paid_time, customer_id, id),
    KEY idx_withdrawal_payment_bank (payment_bank_id),
    CONSTRAINT ck_withdrawal_amount CHECK (
        amount > 0 AND amount = TRUNCATE(amount, 0)
    ),
    CONSTRAINT ck_withdrawal_fee CHECK (
        fee >= 0 AND fee = TRUNCATE(fee, 0)
    ),
    CONSTRAINT ck_withdrawal_net CHECK (
        net_amount > 0 AND net_amount = amount - fee
            AND net_amount = TRUNCATE(net_amount, 0)
    ),
    CONSTRAINT ck_withdrawal_status CHECK (
        status IN (
            'PENDING', 'APPROVED', 'TRANSFER_INITIATING',
            'TRANSFERRING', 'TRANSFER_RETRY_PENDING',
            'REJECTED', 'PAID', 'TRANSFER_FAILED'
        )
    ),
    CONSTRAINT ck_withdrawal_termination_reason CHECK (
        (status = 'TRANSFER_FAILED'
            AND termination_reason IS NOT NULL
            AND CHAR_LENGTH(termination_reason) > 0)
        OR (status <> 'TRANSFER_FAILED' AND termination_reason IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Withdrawal';

CREATE TABLE IF NOT EXISTS nv_withdrawal_recipient_change_log (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal Recipient Change Log ID',
    create_time datetime(6) NOT NULL COMMENT '操作时间（UTC）',
    withdrawal_id bigint NOT NULL COMMENT 'Withdrawal ID',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    admin_id bigint NOT NULL COMMENT 'Admin User ID',
    reason varchar(500) NOT NULL COMMENT '修改原因',
    before_payment_bank_id bigint NOT NULL,
    before_bank_name varchar(100) NOT NULL,
    before_account_holder varchar(100) NOT NULL,
    before_dial_code varchar(4) DEFAULT NULL,
    before_phone varchar(15) DEFAULT NULL,
    before_account_number varchar(191) NOT NULL,
    after_payment_bank_id bigint NOT NULL,
    after_bank_name varchar(100) NOT NULL,
    after_account_holder varchar(100) NOT NULL,
    after_dial_code varchar(4) DEFAULT NULL,
    after_phone varchar(15) DEFAULT NULL,
    after_account_number varchar(191) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_withdrawal_recipient_change_log_withdrawal (
        withdrawal_id, create_time, id
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Withdrawal Recipient Change Log';

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_FEE_RATE', '0.00'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_FEE_RATE');

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_MIN_AMOUNT', '1000'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_MIN_AMOUNT');

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_MAX_AMOUNT', '1000000'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_MAX_AMOUNT');

INSERT INTO nv_setting (name, value)
SELECT seed.name, seed.value
FROM (
    SELECT 'WITHDRAWAL_SUBMISSION_WINDOW_ENABLED' AS name, 'true' AS value
    UNION ALL SELECT 'WITHDRAWAL_SUBMISSION_WEEKDAYS',
        'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY'
    UNION ALL SELECT 'WITHDRAWAL_SUBMISSION_START_TIME', '09:00'
    UNION ALL SELECT 'WITHDRAWAL_SUBMISSION_END_TIME', '12:00'
    UNION ALL SELECT 'WITHDRAWAL_SUBMISSION_TIME_ZONE', 'Africa/Lagos'
    UNION ALL SELECT 'WORK_SCHEDULE_WEEKDAYS',
        'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY'
    UNION ALL SELECT 'WORK_SCHEDULE_TIME_ZONE', 'Africa/Lagos'
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting setting_record WHERE setting_record.name = seed.name
);

INSERT INTO nv_withdrawal_amount_option (create_time, amount)
SELECT UTC_TIMESTAMP(6), source.amount
FROM (
    SELECT 1000.00 AS amount UNION ALL
    SELECT 3000.00 UNION ALL
    SELECT 5000.00 UNION ALL
    SELECT 10000.00 UNION ALL
    SELECT 30000.00 UNION ALL
    SELECT 50000.00 UNION ALL
    SELECT 100000.00 UNION ALL
    SELECT 300000.00 UNION ALL
    SELECT 500000.00 UNION ALL
    SELECT 1000000.00
) source
WHERE NOT EXISTS (SELECT 1 FROM nv_withdrawal_amount_option);

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_DAILY_LIMIT', '1'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_DAILY_LIMIT');
