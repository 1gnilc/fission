-- Customer financial foundations.
-- Depends on scripts 01 through 10.

SET NAMES utf8mb4;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Setting Log';

CREATE TABLE IF NOT EXISTS nv_customer_ledger (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Customer Balance Ledger Entry ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    amount decimal(19,2) NOT NULL COMMENT '正数变动金额',
    direction varchar(16) NOT NULL COMMENT 'INCOME 或 EXPENSE',
    type varchar(32) NOT NULL COMMENT '余额变动类型',
    ref varchar(64) NOT NULL COMMENT '触发余额变动的业务记录引用',
    balance_before decimal(19,2) NOT NULL COMMENT '变动前可用余额',
    balance_after decimal(19,2) NOT NULL COMMENT '变动后可用余额',
    remark varchar(500) DEFAULT NULL COMMENT '可选备注',
    PRIMARY KEY (id),
    KEY idx_customer_ledger_created (customer_id, create_time, id),
    CONSTRAINT ck_ledger_amount CHECK (amount > 0),
    CONSTRAINT ck_ledger_direction CHECK (direction IN ('INCOME', 'EXPENSE')),
    CONSTRAINT ck_ledger_balances CHECK (balance_before >= 0 AND balance_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Customer Balance Ledger';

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

INSERT INTO nv_setting (name, value)
SELECT 'NORMAL_REGISTRATION_COUNTRY_CODES', '[]'
WHERE NOT EXISTS (
    SELECT 1
    FROM nv_setting
    WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES'
);
