-- Cash Bonus resources required by the final role catalog.
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_cash_bonus_participation (
    id bigint NOT NULL AUTO_INCREMENT,
    customer_id bigint NOT NULL,
    create_time datetime(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cash_bonus_participation_customer (customer_id),
    KEY idx_cash_bonus_participation_created (create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nv_cash_bonus_reward (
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

INSERT INTO nv_setting (name, value) VALUES
    ('CASH_BONUS_ENABLED', 'false'),
    ('CASH_BONUS_AMOUNT', '1000000.00'),
    ('CASH_BONUS_VIP_LEVEL', '1'),
    ('CASH_BONUS_INVITE_VIP_LEVEL', '1'),
    ('CASH_BONUS_INVITE_COUNT', '20'),
    ('CASH_BONUS_REFERRAL_TIER', 'DIAMOND'),
    ('CASH_BONUS_FINAL_VIP_LEVEL', '5'),
    ('CASH_BONUS_FINAL_INVITE_COUNT', '5')
ON DUPLICATE KEY UPDATE value = nv_setting.value;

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
FROM cash_bonus_permission_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_permission permission WHERE permission.code = CONCAT('POST:', seed.target));

UPDATE az_permission permission
JOIN cash_bonus_permission_seed seed ON permission.code = CONCAT('POST:', seed.target)
SET permission.del = 0,
    permission.target_identifier = seed.target,
    permission.target_qualifier = 'POST',
    permission.public_access = seed.public_access,
    permission.built_in = 1;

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
FROM cash_bonus_menu_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

UPDATE az_menu menu
JOIN cash_bonus_menu_seed seed ON seed.name = menu.name
LEFT JOIN az_menu parent ON parent.name = seed.parent_name
SET menu.del = 0,
    menu.pid = COALESCE(parent.id, 0),
    menu.type = seed.type,
    menu.status = 1,
    menu.access_code = seed.access_code,
    menu.path = seed.path,
    menu.component = seed.component,
    menu.keep_alive = seed.keep_alive,
    menu.icon = seed.icon,
    menu.`order` = seed.menu_order,
    menu.title = seed.title,
    menu.built_in = 1;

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
    ('admin', 'menu.cashBonus.rewardsExport', 'yo-NG', 'Ṣe àgbéjáde àkọsílẹ̀ ìsanwó', UTC_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE i18n_value = sys_i18n.i18n_value;

DROP TEMPORARY TABLE cash_bonus_menu_seed;
DROP TEMPORARY TABLE cash_bonus_permission_seed;
