-- Customer 身份与团队成员当前版本空库结构。
-- 依赖先执行 01 至 07。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_customer (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '客户资料主键 nv_customer.id',
    del tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记：0 表示有效，1 表示已删除',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    user_id bigint NOT NULL COMMENT '对应的 RBAC 全局用户主键 az_user.id',
    dial_code varchar(3) NOT NULL COMMENT '国家电话区号，不含加号；与本地手机号共同确定客户身份',
    phone varchar(15) NOT NULL COMMENT '仅数字的本地手机号，与国家电话区号共同唯一确定客户身份，校验后按原值保存',
    password varchar(100) NOT NULL COMMENT '登录密码的 BCrypt 哈希，不存储或返回明文',
    payment_password varchar(100) DEFAULT NULL COMMENT '六位支付密码的 BCrypt 哈希；NULL 表示尚未设置',
    nickname varchar(255) NOT NULL COMMENT '展示昵称',
    avatar varchar(500) DEFAULT NULL COMMENT '可选头像的托管图片对象键；未设置时为空',
    email varchar(255) DEFAULT NULL COMMENT '可选邮箱，未设置时为空',
    status tinyint(1) NOT NULL DEFAULT '1' COMMENT '客户访问状态：0 停用、1 启用；独立于统计分类和已存在资金处理',
    real_customer tinyint(1) NOT NULL DEFAULT '1'
        COMMENT '当前是否计入真实客户运营统计：0 否、1 是；不改变访问权限或资金资格',
    balance decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT '客户可用余额的权威快照，单位 NGN、两位小数，余额变化与流水证据原子提交',
    daily_earning_rate_override decimal(5,2) DEFAULT NULL
        COMMENT '客户日收益率覆盖值，单位百分比、两位小数，范围 0.01 至 100.00；NULL 采用产品值，仅影响之后收益',
    deposit_total decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT '累计成功充值的平台入账金额，单位 NGN、两位小数，不含赠金和推荐奖励；原始正数付款舍入为零时不增加此值',
    withdraw_total decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT '累计已支付提现的申请全额，单位 NGN、两位小数且为整数；包含手续费，失败或拒绝不计入',
    qualified_count bigint NOT NULL DEFAULT '0' COMMENT '已获得首次充值资格的直接推荐人数，每名直接推荐客户最多计入一次，不受真实客户统计分类影响',
    ever_purchased_product tinyint(1) NOT NULL DEFAULT '0'
        COMMENT '是否曾成功购买收益产品：0 否、1 是；一经成立永久取得提现资格，订单到期不撤销',
    referral_tier varchar(16) NOT NULL DEFAULT 'REGULAR' COMMENT '当前推荐奖励档位：REGULAR、GOLD、PLATINUM 或 DIAMOND，与 L1 至 L3 推荐层级不同',
    auto_tier tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否自动晋级推荐档位：0 否、1 是；手工设档后关闭，重启按有效直推人数补足且不降级',
    invitation_code char(6) NOT NULL COMMENT '不可变的六位数字邀请码，保留前导零，000000 不可用',
    referrer_id bigint DEFAULT NULL COMMENT '不可变的直接邀请客户主键 nv_customer.id；顶层客户为 NULL',
    reg_ip varchar(45) NOT NULL COMMENT '注册时解析到的客户端 IP',
    reg_country_code varchar(16) NOT NULL DEFAULT 'unknown' COMMENT '注册 IP 对应的两位国家或地区代码，无法解析时为 unknown',
    reg_region varchar(255) NOT NULL DEFAULT 'unknown' COMMENT '注册 IP 对应的地区，无法解析时为 unknown',
    reg_city varchar(255) NOT NULL DEFAULT 'unknown' COMMENT '注册 IP 对应的城市，无法解析时为 unknown',
    active_ip varchar(45) DEFAULT NULL COMMENT '最近一次离线转在线时解析到的客户端 IP；尚未记录活动时为空',
    active_country_code varchar(16) DEFAULT NULL COMMENT '最近活跃 IP 对应的两位国家或地区代码；尚未记录活动时为空，记录后无法解析时为 unknown',
    active_region varchar(255) DEFAULT NULL COMMENT '最近活跃 IP 对应的地区；尚未记录活动时为空，记录后无法解析时为 unknown',
    active_city varchar(255) DEFAULT NULL COMMENT '最近活跃 IP 对应的城市；尚未记录活动时为空，记录后无法解析时为 unknown',
    PRIMARY KEY (id),
    UNIQUE KEY uk_phone_identity (dial_code, phone),
    UNIQUE KEY uk_user_id (user_id),
    UNIQUE KEY uk_invitation_code (invitation_code),
    KEY idx_referrer (referrer_id),
    KEY idx_status (status),
    KEY idx_customer_real_created (real_customer, create_time, id),
    CONSTRAINT ck_customer_daily_earning_rate_override CHECK (
        daily_earning_rate_override IS NULL
        OR daily_earning_rate_override BETWEEN 0.01 AND 100.00
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户身份、访问状态及资金快照';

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
    'ALTER TABLE nv_customer ADD COLUMN real_customer tinyint(1) NOT NULL DEFAULT 1 COMMENT ''当前是否计入真实客户运营统计：0 否、1 是；不改变访问权限或资金资格'' AFTER status',
    'SELECT 1'
);
PREPARE customer_real_customer_statement FROM @customer_real_customer_ddl;
EXECUTE customer_real_customer_statement;
DEALLOCATE PREPARE customer_real_customer_statement;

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
    'ALTER TABLE nv_customer ADD COLUMN payment_password varchar(100) DEFAULT NULL COMMENT ''六位支付密码的 BCrypt 哈希；NULL 表示尚未设置'' AFTER password',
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
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    customer_id bigint NOT NULL COMMENT '观察此推荐关系的祖先客户主键 nv_customer.id',
    team_customer_id bigint NOT NULL COMMENT '该祖先下的团队成员客户主键 nv_customer.id',
    level tinyint NOT NULL COMMENT '团队成员相对祖先的推荐层级：1、2、3',
    qualified tinyint(1) NOT NULL DEFAULT '0' COMMENT 'L1 直接推荐是否已取得首次充值资格：0 否、1 是；L2 和 L3 不参与该资格',
    PRIMARY KEY (id),
    UNIQUE KEY uk_team_customer (customer_id, team_customer_id),
    UNIQUE KEY uk_team_customer_level (team_customer_id, level),
    KEY idx_customer_level (customer_id, level),
    CONSTRAINT ck_team_customer_level CHECK (level BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户在祖先视角下的三级推荐团队关系';

CREATE TABLE IF NOT EXISTS nv_customer_activity_hour (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    create_time datetime(6) NOT NULL COMMENT '首次记录该客户在此小时内活跃事实的 UTC 时间点',
    customer_id bigint NOT NULL COMMENT '客户主键，与 RBAC 用户主键不同',
    active_hour datetime(6) NOT NULL COMMENT '发生客户活动的 UTC 整点；同一客户同一小时至多一条',
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_activity_hour (customer_id, active_hour),
    KEY idx_customer_activity_hour (active_hour, customer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='每名客户每个 UTC 小时的持久化活跃事实';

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

-- 初始化拥有首个邀请分支的顶层客户。
-- 初始密码的 BCrypt 哈希对应：aA80666888..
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

-- 为所有未删除且 RBAC 身份仍有效的客户恢复必需的基础角色；历史已删除绑定保持删除状态。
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
