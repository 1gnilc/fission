-- Customer 身份与团队成员当前版本空库结构。
-- 依赖先执行 01 至 07。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_customer (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Customer ID',
    del tinyint NOT NULL DEFAULT '0' COMMENT '删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    user_id bigint NOT NULL COMMENT 'RBAC 全局用户 ID',
    dial_code varchar(3) NOT NULL COMMENT '国家电话区号，不包含加号',
    phone varchar(15) NOT NULL COMMENT '仅含数字的本地手机号',
    password varchar(100) NOT NULL COMMENT 'BCrypt 密码哈希',
    payment_password varchar(100) DEFAULT NULL COMMENT 'Customer 支付密码 BCrypt 哈希',
    nickname varchar(255) NOT NULL COMMENT '昵称',
    avatar varchar(500) DEFAULT NULL COMMENT '头像对象键',
    email varchar(255) DEFAULT NULL COMMENT '可选邮箱',
    status tinyint(1) NOT NULL DEFAULT '1' COMMENT '启用状态',
    real_customer tinyint(1) NOT NULL DEFAULT '1'
        COMMENT '是否为参与运营统计的真实 Customer',
    agent tinyint(1) NOT NULL DEFAULT '0'
        COMMENT '是否为代理 Customer',
    balance decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT '可用 NGN 余额',
    compute_wallet_balance decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT '算力钱包余额',
    compute_earning_total decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT '累计算力收益金额',
    daily_earning_rate_override decimal(5,2) DEFAULT NULL
        COMMENT '覆盖所有 Product 的 Customer Daily Earning Rate',
    deposit_total decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT '累计已付 Deposit Principal',
    withdraw_total decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT '累计已付 Withdrawal 金额',
    qualified_count bigint NOT NULL DEFAULT '0' COMMENT 'Qualified Direct Referral 数量',
    ever_purchased_product tinyint(1) NOT NULL DEFAULT '0'
        COMMENT '是否曾经成功购买过 Earning Product',
    vip_level tinyint unsigned NOT NULL DEFAULT 0 COMMENT 'Permanent VIP Level',
    vip_experience decimal(23,2) NOT NULL DEFAULT 0.00 COMMENT 'Cumulative VIP Experience',
    referral_tier varchar(16) NOT NULL DEFAULT 'REGULAR' COMMENT '当前 Referral Tier',
    auto_tier tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否自动进行 Referral Tier Progression',
    invitation_code char(6) NOT NULL COMMENT '不可变邀请码',
    referrer_id bigint DEFAULT NULL COMMENT '不可变直接推荐人 Customer ID',
    reg_ip varchar(45) NOT NULL COMMENT '注册 Client IP',
    reg_country_code varchar(16) NOT NULL DEFAULT 'unknown' COMMENT '注册 IP 的国家代码或 unknown',
    reg_region varchar(255) NOT NULL DEFAULT 'unknown' COMMENT '注册 IP 的地区或 unknown',
    reg_city varchar(255) NOT NULL DEFAULT 'unknown' COMMENT '注册 IP 的城市或 unknown',
    active_ip varchar(45) DEFAULT NULL COMMENT '最近离线到在线转换的 Client IP',
    active_country_code varchar(16) DEFAULT NULL COMMENT 'Active IP 的国家代码或 unknown',
    active_region varchar(255) DEFAULT NULL COMMENT 'Active IP 的地区或 unknown',
    active_city varchar(255) DEFAULT NULL COMMENT 'Active IP 的城市或 unknown',
    active_time datetime(6) DEFAULT NULL COMMENT '最近离线到在线转换时间（UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_phone_identity (dial_code, phone),
    UNIQUE KEY uk_user_id (user_id),
    UNIQUE KEY uk_invitation_code (invitation_code),
    KEY idx_referrer (referrer_id),
    KEY idx_status (status),
    KEY idx_customer_real_created (real_customer, create_time, id),
    CONSTRAINT ck_customer_vip_level CHECK (vip_level BETWEEN 0 AND 10),
    CONSTRAINT ck_customer_vip_experience CHECK (vip_experience >= 0),
    CONSTRAINT ck_customer_daily_earning_rate_override CHECK (
        daily_earning_rate_override IS NULL
        OR daily_earning_rate_override BETWEEN 0.01 AND 100.00
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Customer';

ALTER TABLE nv_customer
    ALTER COLUMN auto_tier SET DEFAULT 0;

SET @customer_real_customer_exists := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'nv_customer'
      AND column_name = 'real_customer'
);
SET @customer_real_customer_ddl := IF(
    @customer_real_customer_exists = 0,
    'ALTER TABLE nv_customer ADD COLUMN real_customer tinyint(1) NOT NULL DEFAULT 1 COMMENT ''是否为参与运营统计的真实 Customer'' AFTER status',
    'SELECT 1'
);
PREPARE customer_real_customer_statement FROM @customer_real_customer_ddl;
EXECUTE customer_real_customer_statement;
DEALLOCATE PREPARE customer_real_customer_statement;

SET @customer_agent_exists := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'nv_customer'
      AND column_name = 'agent'
);
SET @customer_agent_ddl := IF(
    @customer_agent_exists = 0,
    'ALTER TABLE nv_customer ADD COLUMN agent tinyint(1) NOT NULL DEFAULT 0 COMMENT ''是否为代理 Customer'' AFTER real_customer',
    'SELECT 1'
);
PREPARE customer_agent_statement FROM @customer_agent_ddl;
EXECUTE customer_agent_statement;
DEALLOCATE PREPARE customer_agent_statement;

SET @customer_active_time_exists := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'nv_customer'
      AND column_name = 'active_time'
);
SET @customer_legacy_active_time_exists := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'nv_customer'
      AND column_name = 'last_active_time'
);
SET @customer_active_time_ddl := CASE
    WHEN @customer_active_time_exists = 0
     AND @customer_legacy_active_time_exists = 1
    THEN 'ALTER TABLE nv_customer CHANGE COLUMN last_active_time active_time datetime(6) DEFAULT NULL COMMENT ''最近离线到在线转换时间（UTC）'''
    WHEN @customer_active_time_exists = 0
    THEN 'ALTER TABLE nv_customer ADD COLUMN active_time datetime(6) DEFAULT NULL COMMENT ''最近离线到在线转换时间（UTC）'' AFTER active_city'
    ELSE 'SELECT 1'
END;
PREPARE customer_active_time_statement FROM @customer_active_time_ddl;
EXECUTE customer_active_time_statement;
DEALLOCATE PREPARE customer_active_time_statement;

SET @customer_real_created_index_exists := (
    SELECT COUNT(*)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'nv_customer'
      AND index_name = 'idx_customer_real_created'
);
SET @customer_real_created_index_ddl := IF(
    @customer_real_created_index_exists = 0,
    'ALTER TABLE nv_customer ADD KEY idx_customer_real_created (real_customer, create_time, id)',
    'SELECT 1'
);
PREPARE customer_real_created_index_statement
    FROM @customer_real_created_index_ddl;
EXECUTE customer_real_created_index_statement;
DEALLOCATE PREPARE customer_real_created_index_statement;

SET @customer_payment_password_exists := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'nv_customer'
      AND column_name = 'payment_password'
);
SET @customer_payment_password_ddl := IF(
    @customer_payment_password_exists = 0,
    'ALTER TABLE nv_customer ADD COLUMN payment_password varchar(100) DEFAULT NULL COMMENT ''Customer 支付密码 BCrypt 哈希'' AFTER password',
    'SELECT 1'
);
PREPARE customer_payment_password_statement FROM @customer_payment_password_ddl;
EXECUTE customer_payment_password_statement;
DEALLOCATE PREPARE customer_payment_password_statement;

UPDATE nv_customer
SET payment_password = NULL
WHERE payment_password IS NOT NULL
  AND TRIM(payment_password) = '';

CREATE TABLE IF NOT EXISTS nv_team_customer (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Team Customer ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    customer_id bigint NOT NULL COMMENT '团队所属 Customer ID',
    team_customer_id bigint NOT NULL COMMENT '团队成员 Customer ID',
    level tinyint NOT NULL COMMENT '团队成员层级，1 至 3',
    qualified tinyint(1) NOT NULL DEFAULT '0' COMMENT 'L1 Team Customer 是否已成为 Qualified Direct Referral',
    PRIMARY KEY (id),
    UNIQUE KEY uk_team_customer (customer_id, team_customer_id),
    UNIQUE KEY uk_team_customer_level (team_customer_id, level),
    KEY idx_customer_level (customer_id, level),
    CONSTRAINT ck_team_customer_level CHECK (level BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Customer 团队成员';

CREATE TABLE IF NOT EXISTS nv_customer_activity_hour (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Customer Activity Hour ID',
    create_time datetime(6) NOT NULL COMMENT '首次记录时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    active_hour datetime(6) NOT NULL COMMENT '活动发生的 UTC 整点小时',
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_activity_hour (customer_id, active_hour),
    KEY idx_customer_activity_hour (active_hour, customer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Customer 每小时活动事实';

UPDATE az_role
SET del = 0,
    name = '客户基础访问',
    remark = 'Customer 基础访问',
    built_in = 1
WHERE code = 'customer';

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, 'customer', '客户基础访问',
       'Customer 基础访问', 1
WHERE NOT EXISTS (
    SELECT 1 FROM az_role WHERE code = 'customer'
);

-- Initialize the top-level Customer that owns the first invitation branch.
-- The password is BCrypt for: aA80666888..
SET @default_customer_existing_user_id := (
    SELECT user_id
    FROM nv_customer
    WHERE dial_code = '234'
      AND phone = '80666888'
    LIMIT 1
);

INSERT INTO az_user (id, del, create_time, update_time)
SELECT @default_customer_existing_user_id, 0, UTC_TIMESTAMP(6), NULL
WHERE @default_customer_existing_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user WHERE id = @default_customer_existing_user_id
  );

INSERT INTO az_user (del, create_time, update_time)
SELECT 0, UTC_TIMESTAMP(6), NULL
WHERE @default_customer_existing_user_id IS NULL;

SET @default_customer_user_id := COALESCE(
    @default_customer_existing_user_id,
    LAST_INSERT_ID()
);

UPDATE az_user
SET del = 0,
    update_time = UTC_TIMESTAMP(6)
WHERE id = @default_customer_user_id;

INSERT INTO nv_customer (
    del, create_time, update_time, user_id, dial_code, phone, password,
    nickname, status, invitation_code, referrer_id, reg_ip,
    reg_country_code, reg_region, reg_city
)
SELECT
    0, UTC_TIMESTAMP(6), NULL, @default_customer_user_id, '234', '80666888',
    '$2a$10$4pdFGuDEbVtQW63i6pucoeH9qLq8NizXTdjjOZSa.VNsYU3BMqzPu',
    '80666888', 1, '666888', NULL, '127.0.0.1',
    'unknown', 'unknown', 'unknown'
WHERE NOT EXISTS (
    SELECT 1
    FROM nv_customer
    WHERE dial_code = '234'
      AND phone = '80666888'
);

UPDATE nv_customer
SET del = 0,
    status = 1,
    referrer_id = NULL,
    update_time = UTC_TIMESTAMP(6)
WHERE dial_code = '234'
  AND phone = '80666888';

SET @default_customer_role_id := (
    SELECT id
    FROM az_role
    WHERE code = 'customer'
      AND del = 0
    LIMIT 1
);

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL,
       @default_customer_user_id, @default_customer_role_id
WHERE @default_customer_user_id IS NOT NULL
  AND @default_customer_role_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1
      FROM az_user_role
      WHERE user_id = @default_customer_user_id
        AND role_id = @default_customer_role_id
        AND del = 0
  );

-- Restore the mandatory baseline role for every non-deleted Customer whose RBAC
-- identity is still active. Historical deleted bindings remain deleted.
INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, customer.user_id, role.id
FROM nv_customer customer
JOIN az_user rbac_user
  ON rbac_user.id = customer.user_id
 AND rbac_user.del = 0
JOIN az_role role
  ON role.code = 'customer'
 AND role.del = 0
WHERE customer.del = 0
  AND NOT EXISTS (
      SELECT 1
      FROM az_user_role binding
      WHERE binding.user_id = customer.user_id
        AND binding.role_id = role.id
        AND binding.del = 0
  );
