-- Withdrawal banks, accounts, amount options, requests, and settings.
-- Depends on scripts 01 through 14.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_withdrawal_bank (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal Bank ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    name varchar(100) NOT NULL COMMENT 'Bank 展示名称',
    code varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '不可变 opaque Bank code',
    status tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否可用于新 Withdrawal Account',
    PRIMARY KEY (id),
    UNIQUE KEY uk_withdrawal_bank_code (code),
    KEY idx_withdrawal_bank_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Withdrawal Bank';

CREATE TABLE IF NOT EXISTS nv_withdrawal_account (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal Account ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    holder varchar(100) NOT NULL COMMENT '规范化 account holder',
    account_number varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '规范化 account number；删除时追加 ID',
    bank_code varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Withdrawal Bank code',
    PRIMARY KEY (id),
    UNIQUE KEY uk_withdrawal_account_identity (bank_code, account_number),
    KEY idx_withdrawal_account_customer (customer_id, create_time, id),
    KEY idx_withdrawal_account_bank (bank_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Customer Withdrawal Account';

CREATE TABLE IF NOT EXISTS nv_withdrawal_amount_option (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal Amount Option ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    amount decimal(19,2) NOT NULL COMMENT '预定义 Withdrawal amount',
    PRIMARY KEY (id),
    UNIQUE KEY uk_withdrawal_amount_option (amount),
    CONSTRAINT ck_withdrawal_amount_option CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Withdrawal Amount Option';

CREATE TABLE IF NOT EXISTS nv_withdrawal (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Withdrawal ID',
    create_time datetime(6) NOT NULL COMMENT '申请时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    withdrawal_account_id bigint NOT NULL COMMENT '创建时选中的 Withdrawal Account ID',
    holder varchar(100) NOT NULL COMMENT 'Account holder snapshot',
    account_number varchar(191) NOT NULL COMMENT '完整 account number snapshot',
    bank_code varchar(191) NOT NULL COMMENT 'Bank code snapshot',
    bank_name varchar(100) NOT NULL COMMENT 'Bank name snapshot',
    amount decimal(19,2) NOT NULL COMMENT 'Requested amount',
    fee decimal(19,2) NOT NULL COMMENT 'Fee snapshot',
    net_amount decimal(19,2) NOT NULL COMMENT 'Net payout snapshot',
    status varchar(16) NOT NULL COMMENT 'PENDING、APPROVED、REJECTED 或 PAID',
    review_time datetime(6) DEFAULT NULL COMMENT '审核时间（UTC）',
    paid_time datetime(6) DEFAULT NULL COMMENT '标记 paid 时间（UTC）',
    rejection_reason varchar(500) DEFAULT NULL COMMENT '拒绝原因',
    admin_remark varchar(500) DEFAULT NULL COMMENT 'Admin internal remark',
    PRIMARY KEY (id),
    KEY idx_withdrawal_customer_created (customer_id, create_time, id),
    KEY idx_withdrawal_status_created (status, create_time, id),
    CONSTRAINT ck_withdrawal_amount CHECK (amount > 0),
    CONSTRAINT ck_withdrawal_fee CHECK (fee >= 0),
    CONSTRAINT ck_withdrawal_net CHECK (net_amount > 0 AND net_amount = amount - fee),
    CONSTRAINT ck_withdrawal_status CHECK (
        status IN ('PENDING', 'APPROVED', 'REJECTED', 'PAID')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Customer Withdrawal';

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_FEE_RATE', '0.00'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_FEE_RATE');

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_MIN_AMOUNT', '1000.00'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_MIN_AMOUNT');

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_MAX_AMOUNT', '1000000.00'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_MAX_AMOUNT');

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_PROCESSING_START_TIME', '09:00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_PROCESSING_START_TIME'
);

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_PROCESSING_END_TIME', '12:00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_PROCESSING_END_TIME'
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
