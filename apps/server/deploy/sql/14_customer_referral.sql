-- Referral qualification, managed tiers, and Referral Level Reward settings.
-- Depends on scripts 01 through 13.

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
    'ALTER TABLE nv_customer ADD COLUMN ever_deposited tinyint(1) NOT NULL DEFAULT 0 COMMENT ''是否已充值客户'' AFTER qualified_count',
    'SELECT 1'
);
PREPARE ever_deposited_statement FROM @ever_deposited_ddl;
EXECUTE ever_deposited_statement;
DEALLOCATE PREPARE ever_deposited_statement;

CREATE TABLE IF NOT EXISTS nv_referral_tier (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Referral Tier ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    tier varchar(16) NOT NULL COMMENT 'GOLD、PLATINUM 或 DIAMOND',
    threshold int NOT NULL COMMENT 'Qualified Direct Referral 阈值',
    rate decimal(5,2) NOT NULL COMMENT 'Referral Tier Reward 百分比',
    sort_order int NOT NULL COMMENT '固定 managed tier 顺序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_referral_tier (tier),
    UNIQUE KEY uk_referral_tier_order (sort_order),
    CONSTRAINT ck_referral_tier_name CHECK (tier IN ('GOLD', 'PLATINUM', 'DIAMOND')),
    CONSTRAINT ck_referral_tier_threshold CHECK (threshold > 0),
    CONSTRAINT ck_referral_tier_rate CHECK (rate >= 0 AND rate < 100),
    CONSTRAINT ck_referral_tier_order CHECK (sort_order BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='固定 managed Referral Reward Tier';

ALTER TABLE nv_referral_tier
    MODIFY COLUMN threshold int NOT NULL COMMENT 'Qualified Direct Referral 阈值';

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
