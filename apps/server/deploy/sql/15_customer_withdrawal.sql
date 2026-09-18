-- 支付银行、提现账户、金额选项、申请记录和配置。
-- 依赖先执行 01 至 14。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_payment_bank (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '支付银行 ID，独立于各 Provider 的银行路由代码',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记，零表示有效记录',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    name varchar(100) NOT NULL COMMENT '银行展示名称，校验后保留原值',
    symbol varchar(400) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '服务端从银行名称删除 ASCII 空格并按 Locale.ROOT 大写得到的唯一合并标识',
    enabled tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否允许新绑定账户和提交提现：0 否、1 是；不改写已有快照',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_bank_symbol (symbol),
    KEY idx_payment_bank_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='多个 Provider 共享的支付银行身份';

CREATE TABLE IF NOT EXISTS nv_payment_provider_bank_code (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '银行路由映射记录 ID',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    payment_bank_id bigint NOT NULL COMMENT '拥有该路由代码的支付银行 ID',
    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '路由所属 Provider：nekpay、watchpay、suppay、shpay',
    bank_code varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '在该 Provider 范围内唯一的银行路由代码，不是银行展示名称或支付通道代码',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_provider_bank (payment_bank_id, provider),
    UNIQUE KEY uk_payment_provider_bank_code (provider, bank_code),
    KEY idx_payment_provider_bank_code_value (
        bank_code, payment_bank_id, provider
    ),
    CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='支付银行在各 Provider 下的路由代码';

CREATE TABLE IF NOT EXISTS nv_withdrawal_account (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '提现账户记录 ID',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    customer_id bigint NOT NULL COMMENT '唯一绑定此账户的客户主键 nv_customer.id',
    payment_bank_id bigint NOT NULL COMMENT '关联的支付银行 ID',
    account_holder varchar(100) NOT NULL COMMENT '收款账户户名，校验通过后按原值保存',
    account_number varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '完整收款账号，校验后按原值保存；与支付银行 ID 共同构成唯一账户身份',
    PRIMARY KEY (id),
    UNIQUE KEY uk_withdrawal_account_customer (customer_id),
    UNIQUE KEY uk_withdrawal_account_identity (payment_bank_id, account_number),
    KEY idx_withdrawal_account_bank (payment_bank_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='客户保存的唯一提现账户；客户首次绑定，管理员可替换';

CREATE TABLE IF NOT EXISTS nv_withdrawal_amount_option (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '提现金额选项 ID',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    amount decimal(19,2) NOT NULL COMMENT '预定义提现金额，单位 NGN，正整数；创建或更新时必须位于当前提现范围',
    PRIMARY KEY (id),
    UNIQUE KEY uk_withdrawal_amount_option (amount),
    CONSTRAINT ck_withdrawal_amount_option CHECK (
        amount > 0 AND amount = TRUNCATE(amount, 0)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='客户可选的预定义整数 NGN 提现金额';

CREATE TABLE IF NOT EXISTS nv_withdrawal (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '提现业务记录 ID',
    create_time datetime(6) NOT NULL COMMENT '提交提现申请的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    customer_id bigint NOT NULL COMMENT '所属客户 ID',
    payment_bank_id bigint NOT NULL COMMENT '本次提现收款银行 ID；仅在允许的业务状态下由管理员审计变更',
    account_holder varchar(100) NOT NULL COMMENT '本次提现收款户名快照，与客户保存账户分开维护',
    account_number varchar(191) NOT NULL COMMENT '本次提现完整收款账号快照，与客户保存账户分开维护',
    bank_name varchar(100) NOT NULL COMMENT '本次提现收款银行名称快照',
    amount decimal(19,2) NOT NULL COMMENT '提现申请全额，单位 NGN，正整数并以两位小数存储；提交时一次性扣减可用余额',
    fee decimal(19,2) NOT NULL COMMENT '提交时冻结的手续费，单位 NGN、两位小数存储；申请额乘费率后 HALF_UP 到整数',
    net_amount decimal(19,2) NOT NULL COMMENT '提交时冻结的代付净额，单位 NGN、两位小数存储；申请全额减手续费，必须为正整数',
    status varchar(32) NOT NULL COMMENT '提现状态：PENDING 待审核、APPROVED 已通过、TRANSFER_INITIATING 发起中、TRANSFERRING 转账中、TRANSFER_RETRY_PENDING 待重试、REJECTED 已拒绝、PAID 已支付、TRANSFER_FAILED 最终终止',
    review_time datetime(6) DEFAULT NULL COMMENT '管理员通过或拒绝审核的 UTC 时间点；未审核时为 NULL',
    paid_time datetime(6) DEFAULT NULL COMMENT '代付成功结果应用的 UTC 时间点；尚未成功时为 NULL',
    rejection_reason varchar(500) DEFAULT NULL COMMENT '管理员拒绝提现的原因；未拒绝时为 NULL',
    remark varchar(500) DEFAULT NULL COMMENT '管理员内部备注；可通过传入 NULL 清空',
    termination_reason varchar(500) DEFAULT NULL
        COMMENT '管理员最终终止提现时记录的原因；终止后保留首次原因，其他状态为 NULL',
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
  COMMENT='客户提现请求、冻结金额及可受控审计变更的收款资料';

CREATE TABLE IF NOT EXISTS nv_withdrawal_recipient_change_log (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '收款人变更证据 ID',
    create_time datetime(6) NOT NULL COMMENT '执行收款人变更的 UTC 时间点',
    withdrawal_id bigint NOT NULL COMMENT '被修改收款人的提现记录 ID',
    customer_id bigint NOT NULL COMMENT '提现所属客户 ID',
    admin_id bigint NOT NULL COMMENT '执行变更的管理员对应的 RBAC 用户主键 az_user.id',
    reason varchar(500) DEFAULT NULL COMMENT '可选的变更原因；未提供或仅空白时为 NULL',
    before_payment_bank_id bigint NOT NULL COMMENT '变更前支付银行 ID',
    before_bank_name varchar(100) NOT NULL COMMENT '变更前银行名称',
    before_account_holder varchar(100) NOT NULL COMMENT '变更前收款户名',
    before_account_number varchar(191) NOT NULL COMMENT '变更前完整收款账号',
    after_payment_bank_id bigint NOT NULL COMMENT '变更后支付银行 ID',
    after_bank_name varchar(100) NOT NULL COMMENT '变更后银行名称',
    after_account_holder varchar(100) NOT NULL COMMENT '变更后收款户名',
    after_account_number varchar(191) NOT NULL COMMENT '变更后完整收款账号',
    PRIMARY KEY (id),
    KEY idx_withdrawal_recipient_change_log_withdrawal (
        withdrawal_id, create_time, id
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='每次被接受的提现收款人变更及完整前后值证据';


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
