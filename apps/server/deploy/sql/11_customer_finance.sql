-- Customer financial foundations.
-- Depends on scripts 01 through 10.

SET NAMES utf8mb4;

DROP TRIGGER IF EXISTS nv_setting_log_reject_update;
DROP TRIGGER IF EXISTS nv_setting_log_reject_delete;
DROP TRIGGER IF EXISTS nv_ledger_reject_update;
DROP TRIGGER IF EXISTS nv_ledger_reject_delete;

CREATE TABLE IF NOT EXISTS nv_setting (
    name varchar(191) NOT NULL COMMENT '已注册的 Setting 名称',
    value varchar(4000) NOT NULL COMMENT 'Setting 的规范字符串值',
    PRIMARY KEY (name),
    CONSTRAINT ck_setting_name CHECK (name REGEXP '^[A-Z][A-Z0-9_]*$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Setting';

CREATE TABLE IF NOT EXISTS nv_setting_log (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Setting Log ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    name varchar(191) NOT NULL COMMENT 'Setting 名称',
    old_value varchar(4000) DEFAULT NULL COMMENT '变更前规范值；首次创建时为空',
    new_value varchar(4000) NOT NULL COMMENT '变更后规范值',
    admin_id bigint NOT NULL COMMENT '执行变更的 Admin ID',
    PRIMARY KEY (id),
    KEY idx_setting_log_name (name),
    KEY idx_setting_log_admin (admin_id),
    KEY idx_setting_log_created (create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='不可变 Setting Log';

CREATE TABLE IF NOT EXISTS nv_customer_ledger (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Customer Ledger Entry ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    amount decimal(19,2) NOT NULL COMMENT '正数变动金额',
    direction varchar(16) NOT NULL COMMENT 'INCOME 或 EXPENSE',
    type varchar(32) NOT NULL COMMENT '余额变动类型',
    ref varchar(64) NOT NULL COMMENT '触发余额变动的业务记录引用',
    balance_before decimal(19,2) NOT NULL COMMENT '变动前可用余额',
    balance_after decimal(19,2) NOT NULL COMMENT '变动后可用余额',
    remark varchar(500) DEFAULT NULL COMMENT '不可变可选备注',
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_type_ref (customer_id, type, ref),
    KEY idx_customer_ledger_created (customer_id, create_time, id),
    CONSTRAINT ck_ledger_amount CHECK (amount > 0),
    CONSTRAINT ck_ledger_direction CHECK (direction IN ('INCOME', 'EXPENSE')),
    CONSTRAINT ck_ledger_balances CHECK (balance_before >= 0 AND balance_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='不可变 Customer Ledger';

UPDATE nv_setting old_setting
LEFT JOIN nv_setting reg_setting ON reg_setting.name = 'REG_GIFT_AMOUNT'
SET old_setting.name = 'REG_GIFT_AMOUNT'
WHERE old_setting.name = 'REGISTRATION_GIFT_AMOUNT'
  AND reg_setting.name IS NULL;

DELETE old_setting
FROM nv_setting old_setting
JOIN nv_setting reg_setting ON reg_setting.name = 'REG_GIFT_AMOUNT'
WHERE old_setting.name = 'REGISTRATION_GIFT_AMOUNT';

UPDATE nv_setting_log
SET name = 'REG_GIFT_AMOUNT'
WHERE name = 'REGISTRATION_GIFT_AMOUNT';

INSERT INTO nv_setting (name, value)
SELECT 'REG_GIFT_AMOUNT', '0.00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT'
);

CREATE TRIGGER nv_setting_log_reject_update
BEFORE UPDATE ON nv_setting_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Setting Logs are immutable';

CREATE TRIGGER nv_setting_log_reject_delete
BEFORE DELETE ON nv_setting_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Setting Logs are immutable';

CREATE TRIGGER nv_ledger_reject_update
BEFORE UPDATE ON nv_customer_ledger
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Customer Ledger Entries are immutable';

CREATE TRIGGER nv_ledger_reject_delete
BEFORE DELETE ON nv_customer_ledger
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Customer Ledger Entries are immutable';
