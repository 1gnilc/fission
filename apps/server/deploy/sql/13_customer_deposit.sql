-- Deposit configuration, business records, provider transactions, and callback logs.
-- Depends on scripts 01 through 12.

SET NAMES utf8mb4;

DROP TRIGGER IF EXISTS nv_payment_callback_log_reject_update;
DROP TRIGGER IF EXISTS nv_payment_callback_log_reject_delete;

ALTER TABLE nv_setting_log
    MODIFY old_value varchar(4000) DEFAULT NULL COMMENT '变更前规范值；首次创建时为空';

CREATE TABLE IF NOT EXISTS nv_deposit_channel (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Deposit Channel ID',
    del tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    title varchar(100) NOT NULL COMMENT 'Customer 展示标题',
    name varchar(191) NOT NULL COMMENT 'Admin 内部名称',
    gateway varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT 'Provider 网关',
    gateway_hash binary(32) GENERATED ALWAYS AS (UNHEX(SHA2(gateway, 256))) STORED,
    code varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT 'Provider 通道代码',
    secret varchar(4000) NOT NULL COMMENT 'Provider 明文密钥',
    min_amount decimal(19,2) NOT NULL COMMENT '最小 Deposit Principal',
    max_amount decimal(19,2) NOT NULL COMMENT '最大 Deposit Principal',
    status tinyint(1) NOT NULL DEFAULT '1' COMMENT '启用状态',
    PRIMARY KEY (id),
    UNIQUE KEY uk_deposit_channel_name (name),
    UNIQUE KEY uk_deposit_channel_gateway_code (gateway_hash, code),
    KEY idx_deposit_channel_status (status),
    CONSTRAINT ck_deposit_channel_range CHECK (
        min_amount > 0 AND max_amount >= min_amount
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Deposit Channel';

CREATE TABLE IF NOT EXISTS nv_deposit_amount_option (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Deposit Amount Option ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    amount decimal(19,2) NOT NULL COMMENT 'Deposit Principal',
    gift decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT 'Deposit Gift',
    PRIMARY KEY (id),
    UNIQUE KEY uk_deposit_amount_option_amount (amount),
    CONSTRAINT ck_deposit_amount_option_amount CHECK (amount > 0),
    CONSTRAINT ck_deposit_amount_option_gift CHECK (gift >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Deposit Amount Option';

INSERT INTO nv_deposit_channel (
    create_time, title, name, gateway, code, secret,
    min_amount, max_amount, status
)
SELECT UTC_TIMESTAMP(6),
       'Local Mock',
       'local-mock',
       'https://httpbin.org/anything',
       'MOCK',
       'qBubptgoT3YBrRGVZNQ41ehc93ZXtBEHr',
       3000.00,
       5000000.00,
       0
WHERE NOT EXISTS (
          SELECT 1
            FROM nv_deposit_channel
           WHERE name = 'local-mock'
      )
  AND NOT EXISTS (
          SELECT 1
            FROM nv_deposit_channel
           WHERE gateway = 'https://httpbin.org/anything'
             AND code = 'MOCK'
      );

INSERT INTO nv_deposit_amount_option (create_time, amount, gift)
SELECT UTC_TIMESTAMP(6), source.amount, 0.00
FROM (
    SELECT 3000.00 AS amount UNION ALL
    SELECT 10000.00 UNION ALL
    SELECT 30000.00 UNION ALL
    SELECT 90000.00 UNION ALL
    SELECT 250000.00 UNION ALL
    SELECT 800000.00 UNION ALL
    SELECT 2000000.00 UNION ALL
    SELECT 3000000.00 UNION ALL
    SELECT 4000000.00 UNION ALL
    SELECT 5000000.00
) source
WHERE NOT EXISTS (
    SELECT 1
      FROM nv_deposit_amount_option configured
     WHERE configured.amount = source.amount
);

CREATE TABLE IF NOT EXISTS nv_deposit (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Deposit ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    txn_id varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'Payment Transaction ID',
    channel_id bigint NOT NULL COMMENT '创建时选中的 Deposit Channel ID',
    channel_title varchar(100) NOT NULL COMMENT 'Deposit Channel 展示标题快照',
    principal decimal(19,2) NOT NULL COMMENT 'Deposit Principal 快照',
    gift decimal(19,2) NOT NULL COMMENT 'Deposit Gift 快照',
    credit decimal(19,2) NOT NULL COMMENT 'Deposit Credit 快照',
    status varchar(16) NOT NULL COMMENT 'PENDING、PAID 或 CANCELLED',
    paid_time datetime(6) DEFAULT NULL COMMENT '完成时间（UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_deposit_txn_id (txn_id),
    KEY idx_deposit_customer_created (customer_id, create_time, id),
    KEY idx_deposit_status (status),
    CONSTRAINT ck_deposit_principal CHECK (principal > 0),
    CONSTRAINT ck_deposit_gift CHECK (gift >= 0),
    CONSTRAINT ck_deposit_credit CHECK (credit = principal + gift),
    CONSTRAINT ck_deposit_status CHECK (status IN ('PENDING', 'PAID', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Customer Deposit';

CREATE TABLE IF NOT EXISTS nv_payment_transaction (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Transaction ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    deposit_id bigint NOT NULL COMMENT '一对一 Deposit ID',
    txn_id varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '业务 Transaction ID',
    channel_id bigint NOT NULL COMMENT '创建时选中的 Deposit Channel ID',
    status varchar(16) NOT NULL COMMENT 'IN_PROGRESS、COMPLETED 或 CLOSED',
    pay_url varchar(2048) DEFAULT NULL COMMENT 'Provider Payment URL',
    redirect_url varchar(2048) NOT NULL COMMENT 'Customer 浏览器 Redirect URL',
    callback_url varchar(2048) NOT NULL COMMENT 'Provider Callback URL',
    source varchar(16) DEFAULT NULL COMMENT 'PROVIDER 或 ADMIN',
    channel_title varchar(100) NOT NULL COMMENT 'Channel title 快照',
    channel_name varchar(100) NOT NULL COMMENT 'Channel name 快照',
    gateway varchar(2048) NOT NULL COMMENT 'Channel gateway 快照',
    code varchar(128) NOT NULL COMMENT 'Channel code 快照',
    secret varchar(4000) NOT NULL COMMENT 'Channel secret 快照',
    completion_time datetime(6) DEFAULT NULL COMMENT '完成时间（UTC）',
    admin_reason varchar(500) DEFAULT NULL COMMENT 'Admin Deposit Completion 原因',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_txn_id (txn_id),
    UNIQUE KEY uk_payment_deposit (deposit_id),
    KEY idx_payment_created (create_time, id),
    KEY idx_payment_status (status),
    CONSTRAINT ck_payment_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'CLOSED')),
    CONSTRAINT ck_payment_source CHECK (source IS NULL OR source IN ('PROVIDER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Payment Transaction';

CREATE TABLE IF NOT EXISTS nv_payment_callback_log (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Callback Log ID',
    create_time datetime(6) NOT NULL COMMENT '接收时间（UTC）',
    payment_transaction_id bigint NOT NULL COMMENT 'Payment Transaction database ID',
    txn_id varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '业务 Transaction ID',
    raw_body mediumtext NOT NULL COMMENT '最多 64 KiB 的原始请求体',
    result varchar(32) NOT NULL COMMENT 'Callback 处理结果',
    message varchar(500) NOT NULL COMMENT '稳定诊断消息',
    client_ip varchar(45) NOT NULL COMMENT 'Callback Client IP',
    http_status int NOT NULL COMMENT '返回给 Provider 的 HTTP 状态',
    truncated tinyint(1) NOT NULL DEFAULT '0' COMMENT '请求体是否截断',
    PRIMARY KEY (id),
    KEY idx_callback_transaction (payment_transaction_id),
    KEY idx_callback_received (create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='不可变 Payment Callback Log';

CREATE TRIGGER nv_payment_callback_log_reject_update
BEFORE UPDATE ON nv_payment_callback_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Payment Callback Logs are immutable';

CREATE TRIGGER nv_payment_callback_log_reject_delete
BEFORE DELETE ON nv_payment_callback_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Payment Callback Logs are immutable';
