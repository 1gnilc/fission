-- 推荐资格、固定奖励档位和推荐层级奖励配置。
-- 依赖先执行 01 至 13。

SET NAMES utf8mb4;

SET @ever_deposited_exists := (
    SELECT COUNT(*)
      FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'nv_customer'
       AND column_name = 'ever_deposited'
);
SET @ever_deposited_ddl := IF(
    @ever_deposited_exists = 0,
    'ALTER TABLE nv_customer ADD COLUMN ever_deposited tinyint(1) NOT NULL DEFAULT 0 COMMENT ''是否至少有一笔已支付充值：0 否、1 是；原始正数付款舍入为零也可成立'' AFTER qualified_count',
    'SELECT 1'
);
PREPARE ever_deposited_statement FROM @ever_deposited_ddl;
EXECUTE ever_deposited_statement;
DEALLOCATE PREPARE ever_deposited_statement;

CREATE TABLE IF NOT EXISTS nv_referral_tier (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    tier varchar(16) NOT NULL COMMENT '固定推荐奖励档位：GOLD 黄金、PLATINUM 铂金、DIAMOND 钻石；REGULAR 为隐式默认',
    threshold int NOT NULL COMMENT '晋级要求的有效直接推荐人数，必须为正整数且随档位严格递增',
    rate decimal(5,2) NOT NULL COMMENT '推荐档位奖励百分比，精确到两位小数，以充值平台入账金额为基数；应用编辑要求大于 0 且小于 100',
    sort_order int NOT NULL COMMENT '推荐档位的固定顺序，GOLD、PLATINUM、DIAMOND 依次为 1、2、3',
    PRIMARY KEY (id),
    UNIQUE KEY uk_referral_tier (tier),
    UNIQUE KEY uk_referral_tier_order (sort_order),
    CONSTRAINT ck_referral_tier_name CHECK (tier IN ('GOLD', 'PLATINUM', 'DIAMOND')),
    CONSTRAINT ck_referral_tier_threshold CHECK (threshold > 0),
    CONSTRAINT ck_referral_tier_rate CHECK (rate >= 0 AND rate < 100),
    CONSTRAINT ck_referral_tier_order CHECK (sort_order BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='黄金、铂金、钻石三档固定推荐奖励规则；普通档位为隐式默认';

ALTER TABLE nv_referral_tier
    MODIFY COLUMN threshold int NOT NULL COMMENT '晋级要求的有效直接推荐人数，必须为正整数且随档位严格递增';

INSERT INTO nv_referral_tier
    (create_time, tier, threshold, rate, sort_order)
SELECT UTC_TIMESTAMP(6), 'GOLD', 3, 13.00, 1
WHERE NOT EXISTS (SELECT 1 FROM nv_referral_tier WHERE tier = 'GOLD');

INSERT INTO nv_referral_tier
    (create_time, tier, threshold, rate, sort_order)
SELECT UTC_TIMESTAMP(6), 'PLATINUM', 10, 16.00, 2
WHERE NOT EXISTS (SELECT 1 FROM nv_referral_tier WHERE tier = 'PLATINUM');

INSERT INTO nv_referral_tier
    (create_time, tier, threshold, rate, sort_order)
SELECT UTC_TIMESTAMP(6), 'DIAMOND', 20, 20.00, 3
WHERE NOT EXISTS (SELECT 1 FROM nv_referral_tier WHERE tier = 'DIAMOND');

INSERT INTO nv_setting (name, value)
SELECT 'REFERRAL_LEVEL_REWARD_L1_RATE', '10.00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'REFERRAL_LEVEL_REWARD_L1_RATE'
);

INSERT INTO nv_setting (name, value)
SELECT 'REFERRAL_LEVEL_REWARD_L2_RATE', '2.00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'REFERRAL_LEVEL_REWARD_L2_RATE'
);

INSERT INTO nv_setting (name, value)
SELECT 'REFERRAL_LEVEL_REWARD_L3_RATE', '1.00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'REFERRAL_LEVEL_REWARD_L3_RATE'
);
