-- qint_1216 production-copy baseline -> team members, VIP levels, product limits,
-- VIP bonuses and Cash Bonus. MySQL 8.0.37, standalone, run once without --force.
-- Stop writes, back up and select the target database in a fresh mysql session.
-- DDL commits implicitly. Do not combine with the qint_1215 or individual upgrades.
-- Configure all ten VIP rules before running the separate experience backfill.
-- Leave Cash Bonus disabled and assign the new management role separately.
SET NAMES utf8mb4;

SELECT DATABASE() AS target_database, VERSION() AS mysql_version;
CREATE TEMPORARY TABLE qint_1216_precondition (
    valid tinyint NOT NULL,
    CONSTRAINT ck_qint_1216_pre_vip CHECK (valid = 1)
);
INSERT INTO qint_1216_precondition
SELECT (SELECT COUNT(*) FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND ((table_name = 'nv_product' AND constraint_name IN ('uk_product_category_level', 'ck_product_level'))
            OR (table_name = 'nv_customer_product_ledger' AND constraint_name = 'ck_product_ledger_level'))) = 3
   AND NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = DATABASE() AND table_name = 'nv_customer_product_ledger'
                     AND column_name = 'vip_bonus_amount')
   AND (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
          AND column_name IN ('ever_purchased_product', 'daily_earning_rate_override', 'compute_wallet_balance')) = 3
   AND (SELECT COUNT(*) FROM az_permission
        WHERE code IN ('GET:/customer/team-info/{id}', 'POST:/customer/team/page')
          AND del = 0 AND built_in = 1) = 2
   AND (SELECT COUNT(*) FROM az_role WHERE del = 0 AND built_in = 1) = 33
   AND NOT EXISTS (SELECT 1 FROM information_schema.tables
                   WHERE table_schema = DATABASE()
                     AND table_name IN ('nv_cash_bonus_participation', 'nv_cash_bonus_reward'))
   AND NOT EXISTS (SELECT 1 FROM az_role WHERE code = 'cash-bonus:manage')
   AND NOT EXISTS (SELECT 1 FROM az_permission
                   WHERE code LIKE 'POST:/cash-bonus%' OR target_identifier LIKE '/cash-bonus%')
   AND NOT EXISTS (SELECT 1 FROM az_menu
                   WHERE name LIKE 'CashBonus%' OR path LIKE '/cash-bonus%' OR access_code LIKE 'cash-bonus:%')
   AND NOT EXISTS (SELECT 1 FROM nv_setting WHERE LEFT(name, 11) = 'CASH_BONUS_')
   AND NOT EXISTS (SELECT 1 FROM sys_i18n WHERE message_key LIKE 'menu.cashBonus.%')
   AND NOT EXISTS (SELECT 1 FROM az_menu
                   WHERE name = 'CustomerTeamMembers' OR path = '/customer/:customerId/team');
DROP TEMPORARY TABLE qint_1216_precondition;

CREATE TEMPORARY TABLE customer_descendant_precondition (
    valid tinyint NOT NULL CHECK (valid = 1)
);
INSERT INTO customer_descendant_precondition
SELECT IF(
    EXISTS (SELECT 1 FROM az_menu WHERE name='Customer' AND type='catalog' AND del=0)
    AND EXISTS (SELECT 1 FROM az_menu WHERE name='CustomerList' AND type='menu' AND del=0)
    AND (SELECT COUNT(*) FROM az_role WHERE del=0 AND built_in=1 AND code IN (
        'customer:account:manage', 'customer:balance-and-earning:manage',
        'customer:referral:manage', 'customer:withdrawal-account:manage')) = 4,
    1, 0
);
DROP TEMPORARY TABLE customer_descendant_precondition;

CREATE TEMPORARY TABLE vip_level_upgrade_gate (
    valid tinyint NOT NULL,
    CONSTRAINT ck_vip_level_upgrade_baseline CHECK (valid = 1)
);
INSERT INTO vip_level_upgrade_gate (valid)
SELECT (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name IN ('nv_product', 'nv_customer_product_ledger')
          AND column_name = 'level') = 2
   AND NOT EXISTS (
       SELECT 1 FROM information_schema.columns
       WHERE table_schema = DATABASE()
         AND ((table_name = 'nv_product' AND column_name IN ('priority', 'max_active_orders'))
           OR (table_name = 'nv_customer' AND column_name IN ('vip_level', 'vip_experience')))
   )
   AND NOT EXISTS (
       SELECT 1 FROM information_schema.tables
       WHERE table_schema = DATABASE() AND table_name = 'nv_vip_level_rule'
   )
   AND (SELECT COUNT(*) FROM az_role
        WHERE code IN ('customer', 'setting:customer-operations:manage')
          AND del = 0 AND built_in = 1) = 2
   AND EXISTS (SELECT 1 FROM az_menu WHERE name = 'System' AND type = 'catalog' AND del = 0)
   AND EXISTS (
       SELECT 1 FROM az_permission
       WHERE code = 'POST:/market/order/complete-work' AND del = 0 AND built_in = 1
   )
   AND NOT EXISTS (
       SELECT 1 FROM az_permission
       WHERE code IN ('POST:/market/product/complete-work', 'POST:/setting/vip-level',
                      'POST:/setting/vip-level/update', 'POST:/vip-level/progress')
   )
   AND NOT EXISTS (
       SELECT 1 FROM az_menu
       WHERE name IN ('VipLevelSetting', 'VipLevelSettingUpdate')
          OR path = '/system/vip-level' OR access_code = 'setting:vip-level:update'
   );
DROP TEMPORARY TABLE vip_level_upgrade_gate;

-- Team member navigation and retirement of the old team-info grant.
START TRANSACTION;
UPDATE az_role_permission binding
JOIN az_permission permission ON permission.id = binding.permission_id
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE permission.code = 'GET:/customer/team-info/{id}'
  AND binding.del = 0;

UPDATE az_permission
SET del = 1,
    update_time = UTC_TIMESTAMP(6)
WHERE code = 'GET:/customer/team-info/{id}'
  AND del = 0;

INSERT INTO az_menu
    (del, create_time, pid, type, status, name, path, component,
     affix_tab, hide_in_menu, keep_alive, active_path, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), parent.id, 'menu', 1, 'CustomerTeamMembers',
       '/customer/:customerId/team', '/customer/team-members/index',
       0, 1, 0, '/customer/list', 'lucide:network', 20, 'menu.customer.teamMembers.title', 1
FROM az_menu parent
WHERE parent.name='Customer' AND parent.del=0
  AND NOT EXISTS (SELECT 1 FROM az_menu WHERE name='CustomerTeamMembers');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', 'menu.customer.teamMembers.title', seed.locale, seed.label, UTC_TIMESTAMP(6)
FROM (
    SELECT 'en-US' AS locale, 'Team members' AS label
    UNION ALL SELECT 'zh-CN', '团队成员'
    UNION ALL SELECT 'ha-NG', 'Mambobin tawaga'
    UNION ALL SELECT 'yo-NG', 'Àwọn ọmọ ẹgbẹ́'
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n message
    WHERE message.message_key='menu.customer.teamMembers.title'
      AND message.locale COLLATE utf8mb4_unicode_ci=seed.locale
);

INSERT INTO az_role_menu (del, create_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), role.id, menu.id
FROM az_role role
JOIN az_menu menu ON menu.name='CustomerTeamMembers' AND menu.del=0
WHERE role.del=0
  AND ((role.built_in=1 AND role.code IN (
          'customer:account:manage', 'customer:balance-and-earning:manage',
          'customer:referral:manage', 'customer:withdrawal-account:manage'))
       OR (role.built_in=0 AND EXISTS (
           SELECT 1 FROM az_role_menu binding
           JOIN az_menu list_menu ON list_menu.id=binding.menu_id
           WHERE binding.role_id=role.id AND binding.del=0
             AND list_menu.name='CustomerList' AND list_menu.del=0)))
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id=role.id AND binding.menu_id=menu.id AND binding.del=0
  );
COMMIT;

-- Earning products, VIP rules, permissions and menu translations.
ALTER TABLE nv_product
    ADD COLUMN priority int NOT NULL DEFAULT 0 AFTER daily_earning_rate,
    ADD COLUMN max_active_orders int NOT NULL DEFAULT 1 AFTER priority,
    ADD KEY idx_product_priority (priority DESC, id),
    ADD CONSTRAINT ck_product_priority CHECK (priority >= 0),
    ADD CONSTRAINT ck_product_max_active_orders CHECK (max_active_orders > 0);

-- Assign the greatest priority to the product that was displayed first.
UPDATE nv_product product
JOIN (
    SELECT id, ROW_NUMBER() OVER (ORDER BY category_id DESC, level DESC, id DESC) - 1 AS priority
    FROM nv_product
) ranked ON ranked.id = product.id
SET product.priority = ranked.priority;

ALTER TABLE nv_product
    DROP CHECK ck_product_level,
    DROP INDEX uk_product_category_level,
    DROP COLUMN level;

ALTER TABLE nv_customer_product_ledger
    DROP CHECK ck_product_ledger_level,
    DROP COLUMN level,
    ADD COLUMN vip_bonus_amount decimal(23,6) NOT NULL DEFAULT 0.000000 AFTER amount,
    ADD CONSTRAINT ck_product_ledger_vip_bonus CHECK (
        vip_bonus_amount BETWEEN 0 AND amount AND (type = 1 OR vip_bonus_amount = 0)
    );

ALTER TABLE nv_customer
    ADD COLUMN vip_level tinyint unsigned NOT NULL DEFAULT 0
        COMMENT 'Permanent VIP Level' AFTER ever_purchased_product,
    ADD COLUMN vip_experience decimal(23,2) NOT NULL DEFAULT 0.00
        COMMENT 'Cumulative VIP Experience' AFTER vip_level,
    ADD CONSTRAINT ck_customer_vip_level CHECK (vip_level BETWEEN 0 AND 10),
    ADD CONSTRAINT ck_customer_vip_experience CHECK (vip_experience >= 0);

CREATE TABLE nv_vip_level_rule (
    vip_level tinyint unsigned NOT NULL,
    experience_threshold decimal(23,2) NOT NULL,
    vip_bonus_rate decimal(5,2) NOT NULL DEFAULT 0.00,
    PRIMARY KEY (vip_level),
    CONSTRAINT ck_vip_level_rule_level CHECK (vip_level BETWEEN 1 AND 10),
    CONSTRAINT ck_vip_level_rule_threshold CHECK (experience_threshold > 0),
    CONSTRAINT ck_vip_level_rule_bonus CHECK (vip_bonus_rate BETWEEN 0.00 AND 100.00)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='VIP Level Rule';

START TRANSACTION;

-- Preserve the existing grant IDs, including grants held by Custom Roles.
UPDATE az_permission
SET code = 'POST:/market/product/complete-work',
    name = 'POST:/market/product/complete-work',
    target_identifier = '/market/product/complete-work',
    target_qualifier = 'POST',
    public_access = 0,
    update_time = UTC_TIMESTAMP(6)
WHERE code = 'POST:/market/order/complete-work';

INSERT INTO az_permission (
    del, create_time, code, name, target_identifier, target_qualifier, public_access, built_in
)
VALUES
    (0, UTC_TIMESTAMP(6), 'POST:/setting/vip-level', 'POST:/setting/vip-level',
     '/setting/vip-level', 'POST', 0, 1),
    (0, UTC_TIMESTAMP(6), 'POST:/setting/vip-level/update', 'POST:/setting/vip-level/update',
     '/setting/vip-level/update', 'POST', 0, 1),
    (0, UTC_TIMESTAMP(6), 'POST:/vip-level/progress', 'POST:/vip-level/progress',
     '/vip-level/progress', 'POST', 0, 1);

INSERT INTO az_role_permission (del, create_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), role.id, permission.id
FROM az_role role
JOIN az_permission permission ON permission.del = 0
WHERE role.del = 0 AND role.built_in = 1
  AND ((role.code = 'customer'
        AND permission.code IN ('POST:/market/product/complete-work', 'POST:/vip-level/progress'))
    OR (role.code = 'setting:customer-operations:manage'
        AND permission.code IN ('POST:/setting/vip-level', 'POST:/setting/vip-level/update')))
  AND NOT EXISTS (
      SELECT 1 FROM az_role_permission binding
      WHERE binding.role_id = role.id AND binding.permission_id = permission.id AND binding.del = 0
  );

INSERT INTO az_menu (
    del, create_time, pid, type, name, path, component, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), parent.id, 'menu', 'VipLevelSetting',
       '/system/vip-level', '/setting/vip-level/index', 'lucide:shield-check', 75,
       'menu.system.vipLevelSetting.title', 1
FROM az_menu parent
WHERE parent.name = 'System' AND parent.del = 0;

INSERT INTO az_menu (del, create_time, pid, type, access_code, name, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), parent.id, 'button', 'setting:vip-level:update',
       'VipLevelSettingUpdate', 1, 'menu.system.update', 1
FROM az_menu parent
WHERE parent.name = 'VipLevelSetting' AND parent.del = 0;

INSERT INTO az_role_menu (del, create_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), role.id, menu.id
FROM az_role role
JOIN az_menu menu ON menu.name IN ('System', 'VipLevelSetting', 'VipLevelSettingUpdate') AND menu.del = 0
WHERE role.code = 'setting:customer-operations:manage' AND role.del = 0 AND role.built_in = 1
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id = role.id AND binding.menu_id = menu.id AND binding.del = 0
  );

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', 'menu.system.vipLevelSetting.title', seed.locale, seed.i18n_value, UTC_TIMESTAMP(6)
FROM (
    SELECT 'en-US' AS locale, 'VIP Level Settings' AS i18n_value
    UNION ALL SELECT 'zh-CN', 'VIP 等级设置'
    UNION ALL SELECT 'ha-NG', 'Saitunan matakin VIP'
    UNION ALL SELECT 'yo-NG', 'Ètò ìpele VIP'
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n message
    WHERE message.message_key = 'menu.system.vipLevelSetting.title'
      AND message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

COMMIT;

-- Cash Bonus resources from 20_cash_bonus.sql, restricted to first installation.
CREATE TABLE nv_cash_bonus_participation (
    id bigint NOT NULL AUTO_INCREMENT,
    customer_id bigint NOT NULL,
    create_time datetime(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cash_bonus_participation_customer (customer_id),
    KEY idx_cash_bonus_participation_created (create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE nv_cash_bonus_reward (
    id bigint NOT NULL AUTO_INCREMENT,
    customer_id bigint NOT NULL,
    amount decimal(23,6) NOT NULL,
    ledger_id bigint DEFAULT NULL,
    create_time datetime(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cash_bonus_reward_customer (customer_id),
    UNIQUE KEY uk_cash_bonus_reward_ledger (ledger_id),
    KEY idx_cash_bonus_reward_created (create_time, id),
    CONSTRAINT ck_cash_bonus_reward_amount CHECK (amount > 0 AND amount = ROUND(amount, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
INSERT INTO nv_setting (name, value) VALUES
    ('CASH_BONUS_ENABLED', 'false'),
    ('CASH_BONUS_AMOUNT', '1000000.00'),
    ('CASH_BONUS_VIP_LEVEL', '1'),
    ('CASH_BONUS_INVITE_VIP_LEVEL', '1'),
    ('CASH_BONUS_INVITE_COUNT', '20'),
    ('CASH_BONUS_REFERRAL_TIER', 'DIAMOND'),
    ('CASH_BONUS_FINAL_VIP_LEVEL', '5'),
    ('CASH_BONUS_FINAL_INVITE_COUNT', '5');

DROP TEMPORARY TABLE IF EXISTS cash_bonus_permission_seed;
CREATE TEMPORARY TABLE cash_bonus_permission_seed (
    target varchar(255) NOT NULL PRIMARY KEY,
    public_access tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO cash_bonus_permission_seed (target, public_access) VALUES
    ('/cash-bonus/offer', 1),
    ('/cash-bonus/progress', 0),
    ('/cash-bonus/join', 0),
    ('/cash-bonus/claim', 0),
    ('/cash-bonus/friends/page', 0),
    ('/cash-bonus-admin/settings', 0),
    ('/cash-bonus-admin/settings/update', 0),
    ('/cash-bonus-admin/estimate', 0),
    ('/cash-bonus-admin/statistics', 0),
    ('/cash-bonus-admin/participants/page', 0),
    ('/cash-bonus-admin/participants/detail/{customerId}', 0),
    ('/cash-bonus-admin/participants/friends/page', 0),
    ('/cash-bonus-admin/participants/export', 0),
    ('/cash-bonus-admin/rewards/page', 0),
    ('/cash-bonus-admin/rewards/export', 0);

INSERT INTO az_permission (del, create_time, code, name, target_identifier, target_qualifier, public_access, built_in)
SELECT 0, UTC_TIMESTAMP(6), CONCAT('POST:', seed.target), CONCAT('POST:', seed.target),
       seed.target, 'POST', seed.public_access, 1
FROM cash_bonus_permission_seed seed;

DROP TEMPORARY TABLE IF EXISTS cash_bonus_menu_seed;
CREATE TEMPORARY TABLE cash_bonus_menu_seed (
    name varchar(255) NOT NULL PRIMARY KEY,
    parent_name varchar(255),
    type varchar(16) NOT NULL,
    access_code varchar(255),
    path varchar(255),
    component varchar(255),
    title varchar(255) NOT NULL,
    icon varchar(255),
    keep_alive tinyint NOT NULL,
    menu_order int NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO cash_bonus_menu_seed (name, parent_name, type, access_code, path, component, title, icon, keep_alive, menu_order) VALUES
    ('CashBonus', NULL, 'catalog', NULL, '/cash-bonus', 'BasicLayout', 'menu.cashBonus.title', 'lucide:gift', 0, 46),
    ('CashBonusSettings', 'CashBonus', 'menu', NULL, '/cash-bonus/settings', '/cash-bonus/settings/index',
     'menu.cashBonus.settings', NULL, 0, 1),
    ('CashBonusParticipants', 'CashBonus', 'menu', NULL, '/cash-bonus/participants', '/cash-bonus/participants/index',
     'menu.cashBonus.participants', NULL, 1, 2),
    ('CashBonusRewards', 'CashBonus', 'menu', NULL, '/cash-bonus/rewards', '/cash-bonus/rewards/index',
     'menu.cashBonus.rewards', NULL, 1, 3),
    ('CashBonusSettingsUpdate', 'CashBonusSettings', 'button', 'cash-bonus:settings:update', NULL, NULL,
     'menu.cashBonus.settingsUpdate', NULL, 0, 1),
    ('CashBonusSettingsEstimate', 'CashBonusSettings', 'button', 'cash-bonus:settings:estimate', NULL, NULL,
     'menu.cashBonus.settingsEstimate', NULL, 0, 2),
    ('CashBonusParticipantsDetail', 'CashBonusParticipants', 'button', 'cash-bonus:participants:detail', NULL, NULL,
     'menu.cashBonus.participantsDetail', NULL, 0, 1),
    ('CashBonusParticipantsExport', 'CashBonusParticipants', 'button', 'cash-bonus:participants:export', NULL, NULL,
     'menu.cashBonus.participantsExport', NULL, 0, 2),
    ('CashBonusRewardsExport', 'CashBonusRewards', 'button', 'cash-bonus:rewards:export', NULL, NULL,
     'menu.cashBonus.rewardsExport', NULL, 0, 1);

INSERT INTO az_menu (del, create_time, type, status, access_code, name, path, component, keep_alive, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       seed.keep_alive, seed.icon, seed.menu_order, seed.title, 1
FROM cash_bonus_menu_seed seed;

UPDATE az_menu menu
JOIN cash_bonus_menu_seed seed ON seed.name = menu.name
JOIN az_menu parent ON parent.name = seed.parent_name
SET menu.pid = parent.id;

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time) VALUES
    ('admin', 'menu.cashBonus.title', 'zh-CN', '现金奖励', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.title', 'en-US', 'Cash Bonus', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.title', 'ha-NG', 'Kyautar Kuɗi', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.title', 'yo-NG', 'Ẹ̀bùn owó', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settings', 'zh-CN', '活动设置', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settings', 'en-US', 'Bonus settings', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settings', 'ha-NG', 'Saitunan kyautar kuɗi', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settings', 'yo-NG', 'Ètò ẹ̀bùn owó', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participants', 'zh-CN', '参与记录', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participants', 'en-US', 'Participants', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participants', 'ha-NG', 'Masu shiga', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participants', 'yo-NG', 'Àwọn olùkópa', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewards', 'zh-CN', '发奖记录', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewards', 'en-US', 'Payments', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewards', 'ha-NG', 'Biyan kyauta', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewards', 'yo-NG', 'Àkọsílẹ̀ ìsanwó', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsUpdate', 'zh-CN', '修改活动设置及开关', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsUpdate', 'en-US', 'Edit settings and availability', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsUpdate', 'ha-NG', 'Gyara saituna da matsayin kamfen', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsUpdate', 'yo-NG', 'Ṣàtúnṣe ètò àti bóyá ó ṣí', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsEstimate', 'zh-CN', '预估奖励支出', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsEstimate', 'en-US', 'Estimate payout', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsEstimate', 'ha-NG', 'Ƙiyasta kuɗin kyauta', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.settingsEstimate', 'yo-NG', 'Ṣe ìṣírò iye ẹ̀bùn', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsDetail', 'zh-CN', '查看参与详情', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsDetail', 'en-US', 'View participant details', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsDetail', 'ha-NG', 'Duba bayanan mai shiga', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsDetail', 'yo-NG', 'Wo àlàyé olùkópa', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsExport', 'zh-CN', '导出参与记录', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsExport', 'en-US', 'Export participants', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsExport', 'ha-NG', 'Fitar da jerin masu shiga', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.participantsExport', 'yo-NG', 'Ṣe àgbéjáde àtòjọ olùkópa', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewardsExport', 'zh-CN', '导出发奖记录', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewardsExport', 'en-US', 'Export payments', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewardsExport', 'ha-NG', 'Fitar da jerin biyan kyauta', UTC_TIMESTAMP(6)),
    ('admin', 'menu.cashBonus.rewardsExport', 'yo-NG', 'Ṣe àgbéjáde àkọsílẹ̀ ìsanwó', UTC_TIMESTAMP(6));

-- Only the new grants from 21_admin_capability_roles.sql. Keep user assignments intact.
INSERT INTO az_role (del, create_time, code, name, remark, built_in)
VALUES (0, UTC_TIMESTAMP(6), 'cash-bonus:manage', '现金奖励活动管理', '现金奖励活动管理能力', 1);

INSERT INTO az_role_permission (del, create_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), role.id, permission.id
FROM cash_bonus_permission_seed seed
JOIN az_permission permission ON permission.code = CONCAT('POST:', seed.target)
JOIN az_role role ON role.code = CASE WHEN seed.target LIKE '/cash-bonus-admin/%'
                                     THEN 'cash-bonus:manage' ELSE 'customer' END
WHERE seed.public_access = 0 AND role.built_in = 1 AND role.del = 0;

INSERT INTO az_role_menu (del, create_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), role.id, menu.id
FROM cash_bonus_menu_seed seed
JOIN az_menu menu ON menu.name = seed.name
JOIN az_role role ON role.code = 'cash-bonus:manage';

CREATE TEMPORARY TABLE qint_1216_cash_bonus_check (
    valid tinyint NOT NULL,
    CONSTRAINT ck_qint_1216_cash_bonus CHECK (valid = 1)
);
INSERT INTO qint_1216_cash_bonus_check
SELECT (SELECT COUNT(*) FROM nv_setting WHERE LEFT(name, 11) = 'CASH_BONUS_') = 8
   AND EXISTS (SELECT 1 FROM nv_setting WHERE name = 'CASH_BONUS_ENABLED' AND value = 'false')
   AND (SELECT COUNT(*) FROM az_role_permission b
        JOIN az_role r ON r.id = b.role_id
        JOIN az_permission p ON p.id = b.permission_id
        WHERE b.del = 0 AND r.code = 'customer' AND p.code LIKE 'POST:/cash-bonus/%') = 4
   AND (SELECT COUNT(*) FROM az_role_permission b JOIN az_role r ON r.id = b.role_id
        WHERE b.del = 0 AND r.code = 'cash-bonus:manage') = 10
   AND (SELECT COUNT(*) FROM az_role_menu b JOIN az_role r ON r.id = b.role_id
        WHERE b.del = 0 AND r.code = 'cash-bonus:manage') = 9;
COMMIT;

DROP TEMPORARY TABLE qint_1216_cash_bonus_check;
DROP TEMPORARY TABLE cash_bonus_menu_seed;
DROP TEMPORARY TABLE cash_bonus_permission_seed;

-- Read-only reconciliation. Rules must remain empty until the administrator configures them.
SELECT COUNT(*) AS customers, SUM(vip_experience) AS initial_experience FROM nv_customer WHERE del = 0;
SELECT COUNT(*) AS vip_rules FROM nv_vip_level_rule;
SELECT COUNT(*) AS products, MIN(max_active_orders) AS min_limit, MAX(max_active_orders) AS max_limit
FROM nv_product;
SELECT COUNT(*) AS orders, SUM(amount) AS principal, SUM(earned_amount) AS earned, SUM(earning_balance) AS available
FROM nv_customer_product_order WHERE del = 0;
SELECT type, COUNT(*) AS entries, SUM(amount) AS amount, SUM(vip_bonus_amount) AS historical_bonus
FROM nv_customer_product_ledger WHERE del = 0 GROUP BY type ORDER BY type;
SELECT value AS cash_bonus_enabled FROM nv_setting WHERE name = 'CASH_BONUS_ENABLED';
SELECT COUNT(*) AS cash_bonus_admin_assignments FROM az_user_role b
JOIN az_role r ON r.id = b.role_id WHERE r.code = 'cash-bonus:manage' AND b.del = 0;
