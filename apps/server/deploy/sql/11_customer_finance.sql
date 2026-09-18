-- 客户财务基础数据结构。
-- 依赖先执行 01 至 10。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_setting (
    name varchar(191) NOT NULL COMMENT '后端注册的唯一大写配置名称，作为持久化主键',
    value varchar(4000) NOT NULL COMMENT '配置对应的规范字符串值',
    PRIMARY KEY (name),
    CONSTRAINT ck_setting_name CHECK (name REGEXP '^[A-Z][A-Z0-9_]*$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='已注册运行时业务配置的规范值';

CREATE TABLE IF NOT EXISTS nv_setting_log (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '配置变更审计主键',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    name varchar(191) NOT NULL COMMENT '配置的唯一注册名称',
    old_value varchar(4000) DEFAULT NULL COMMENT '变更前规范值；首次创建尚不存在的配置时为 NULL',
    new_value varchar(4000) NOT NULL COMMENT '变更后规范值；删除可选配置时为 NULL',
    admin_id bigint NOT NULL COMMENT '执行变更的管理员资料主键 sys_admin.id',
    PRIMARY KEY (id),
    KEY idx_setting_log_name (name),
    KEY idx_setting_log_admin (admin_id),
    KEY idx_setting_log_created (create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='业务配置变更的前后值及管理员审计记录';

CREATE TABLE IF NOT EXISTS nv_customer_ledger (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '客户余额流水 ID',
    create_time datetime(6) NOT NULL COMMENT '余额变动证据创建的 UTC 时间点',
    customer_id bigint NOT NULL COMMENT '发生余额变化的客户主键 nv_customer.id',
    amount decimal(19,2) NOT NULL COMMENT '本次余额变化的正数金额，单位 NGN、两位小数；加减方向由业务类型确定',
    direction varchar(16) NOT NULL COMMENT '余额变动方向：INCOME 增加、EXPENSE 减少，必须匹配业务类型',
    type varchar(32) NOT NULL COMMENT '余额业务类型：COMPANY_REWARD 公司奖励、DEPOSIT 充值、DEPOSIT_GIFT 赠金、WITHDRAWAL_HOLD 提现占用、WITHDRAWAL_RELEASE 返还、PENALTY 罚款、REGISTRATION_GIFT 注册赠金、WORK_EARNING 工作收益、REFERRAL_LEVEL_REWARD 层级奖励、REFERRAL_TIER_REWARD 档位奖励、PRODUCT_PURCHASE 购买产品、PRODUCT_EARNING_TRANSFER 收益转入',
    ref varchar(64) NOT NULL COMMENT '业务引用：充值、充值赠金及推荐奖励使用充值 ID；提现使用提现 ID；产品购买和收益转入使用产品流水 ID；注册赠金使用客户 ID；人工奖罚使用随机操作编号，不作为通用幂等键',
    balance_before decimal(19,2) NOT NULL COMMENT '本次变动前的可用余额快照，单位 NGN、两位小数',
    balance_after decimal(19,2) NOT NULL COMMENT '本次变动后的可用余额快照，单位 NGN、两位小数，与余额更新原子提交',
    remark varchar(500) DEFAULT NULL COMMENT '该笔余额变动的可选备注',
    PRIMARY KEY (id),
    KEY idx_customer_ledger_created (customer_id, create_time, id),
    CONSTRAINT ck_ledger_amount CHECK (amount > 0),
    CONSTRAINT ck_ledger_direction CHECK (direction IN ('INCOME', 'EXPENSE')),
    CONSTRAINT ck_ledger_balances CHECK (balance_before >= 0 AND balance_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='与客户权威余额快照原子提交的余额变动证据';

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
