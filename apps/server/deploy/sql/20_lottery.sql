-- Lottery resources precede the final capability-role catalog.
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_lottery_round (
    id bigint NOT NULL AUTO_INCREMENT,
    del tinyint NOT NULL DEFAULT 0,
    create_time datetime(6) NOT NULL,
    update_time datetime(6) DEFAULT NULL,
    code varchar(100) NOT NULL,
    start_time datetime(6) NOT NULL,
    draw_time datetime(6) NOT NULL,
    progress_status varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs NOT NULL,
    activity_status varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs NOT NULL,
    virtual_entry_count bigint NOT NULL DEFAULT 0,
    settled_at datetime(6) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_lottery_round_code (code),
    KEY idx_lottery_round_draw (progress_status, draw_time),
    CONSTRAINT ck_lottery_round_interval CHECK (start_time < draw_time),
    CONSTRAINT ck_lottery_round_progress CHECK (progress_status IN ('NOT_STARTED', 'IN_PROGRESS', 'SETTLED')),
    CONSTRAINT ck_lottery_round_activity CHECK (activity_status IN ('ENABLED', 'DISABLED')),
    CONSTRAINT ck_lottery_round_virtual_count CHECK (virtual_entry_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nv_lottery_lock (
    name varchar(32) NOT NULL PRIMARY KEY
) ENGINE=InnoDB DEFAULT CHARSET=ascii;
INSERT INTO nv_lottery_lock (name) VALUES ('SCHEDULE') ON DUPLICATE KEY UPDATE name = VALUES(name);

CREATE TABLE IF NOT EXISTS nv_lottery_prize (
    round_id bigint NOT NULL,
    tier tinyint NOT NULL,
    slot_count int NOT NULL,
    amount decimal(23,6) NOT NULL,
    PRIMARY KEY (round_id, tier),
    CONSTRAINT ck_lottery_prize_tier CHECK (tier BETWEEN 1 AND 10),
    CONSTRAINT ck_lottery_prize_slots CHECK (slot_count >= 1),
    CONSTRAINT ck_lottery_prize_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TEMPORARY TABLE IF EXISTS lottery_permission_seed;
CREATE TABLE IF NOT EXISTS nv_lottery_number (
    id bigint NOT NULL AUTO_INCREMENT,
    round_id bigint NOT NULL,
    number varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs NOT NULL,
    customer_id bigint DEFAULT NULL,
    source_customer_id bigint DEFAULT NULL,
    source_payment_id bigint DEFAULT NULL,
    create_time datetime(6) NOT NULL,
    dial_code varchar(8) DEFAULT NULL,
    phone varchar(15) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_lottery_number_source_customer (source_customer_id),
    UNIQUE KEY uk_lottery_number_source_payment (source_payment_id),
    UNIQUE KEY uk_lottery_number_round_number (round_id, number),
    KEY idx_lottery_number_customer (customer_id, round_id, id),
    KEY idx_lottery_number_round (round_id, customer_id, id),
    CONSTRAINT ck_lottery_number_owner CHECK (
        (customer_id IS NOT NULL AND source_customer_id IS NOT NULL AND source_payment_id IS NOT NULL AND dial_code IS NULL AND phone IS NULL)
        OR (customer_id IS NULL AND source_customer_id IS NULL AND source_payment_id IS NULL AND dial_code IS NOT NULL AND phone IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nv_lottery_winner (
    id bigint NOT NULL AUTO_INCREMENT,
    round_id bigint NOT NULL,
    tier tinyint NOT NULL,
    number_id bigint NOT NULL,
    amount decimal(23,6) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_lottery_winner_number (number_id),
    KEY idx_lottery_winner_round (round_id, tier, id),
    CONSTRAINT ck_lottery_winner_tier CHECK (tier BETWEEN 1 AND 10),
    CONSTRAINT ck_lottery_winner_amount CHECK (amount IS NULL OR amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TEMPORARY TABLE lottery_permission_seed (
    target varchar(255) NOT NULL PRIMARY KEY,
    public_access tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO lottery_permission_seed (target, public_access) VALUES
    ('/lottery-admin/page', 0),
    ('/lottery-admin/info/{id}', 0),
    ('/lottery-admin/create', 0),
    ('/lottery-admin/update/{id}', 0),
    ('/lottery-admin/enable/{id}', 0),
    ('/lottery-admin/disable/{id}', 0),
    ('/lottery-admin/winners/{id}', 0),
    ('/lottery-admin/participants/{id}', 0),
    ('/lottery-admin/numbers/{id}', 0),
    ('/lottery/current', 1),
    ('/lottery/published', 1),
    ('/lottery/my-entry/page', 0);
INSERT INTO az_permission (del, create_time, code, name, target_identifier, target_qualifier, public_access, built_in)
SELECT 0, UTC_TIMESTAMP(6), CONCAT('POST:', seed.target), CONCAT('POST:', seed.target), seed.target, 'POST', seed.public_access, 1
FROM lottery_permission_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_permission p WHERE p.code = CONCAT('POST:', seed.target));
UPDATE az_permission p JOIN lottery_permission_seed seed ON p.code = CONCAT('POST:', seed.target)
SET p.del = 0, p.public_access = seed.public_access, p.built_in = 1,
    p.target_identifier = seed.target, p.target_qualifier = 'POST';

DROP TEMPORARY TABLE IF EXISTS lottery_menu_seed;
CREATE TEMPORARY TABLE lottery_menu_seed (
    name varchar(255) NOT NULL PRIMARY KEY, parent_name varchar(255), type varchar(16) NOT NULL,
    access_code varchar(255), path varchar(255), component varchar(255), title varchar(255) NOT NULL,
    keep_alive tinyint NOT NULL DEFAULT 0, menu_order int NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO lottery_menu_seed (name, parent_name, type, access_code, path, component, title, keep_alive, menu_order) VALUES
    ('Lottery', NULL, 'catalog', NULL, '/lottery', 'BasicLayout', 'menu.lottery.title', 0, 45),
    ('LotteryRound', 'Lottery', 'menu', NULL, '/lottery/round', '/lottery/round/index', 'menu.lottery.round', 1, 1),
    ('LotteryCreate', 'LotteryRound', 'button', 'lottery:create', NULL, NULL, 'menu.lottery.create', 0, 1),
    ('LotteryUpdate', 'LotteryRound', 'button', 'lottery:update', NULL, NULL, 'menu.lottery.update', 0, 2),
    ('LotteryWinners', 'LotteryRound', 'button', 'lottery:winners', NULL, NULL, 'menu.lottery.winners', 0, 3),
    ('LotteryEnable', 'LotteryRound', 'button', 'lottery:enable', NULL, NULL, 'menu.lottery.enable', 0, 4),
    ('LotteryDisable', 'LotteryRound', 'button', 'lottery:disable', NULL, NULL, 'menu.lottery.disable', 0, 5);
INSERT INTO az_menu (del, create_time, pid, type, status, access_code, name, path, component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), COALESCE(parent.id, 0), seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.keep_alive, IF(seed.type = 'catalog', 'lucide:ticket', NULL), seed.menu_order, seed.title, 1
FROM lottery_menu_seed seed LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE (seed.parent_name IS NULL OR parent.id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM az_menu m WHERE m.name = seed.name);
INSERT INTO az_menu (del, create_time, pid, type, status, access_code, name, path, component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), COALESCE(parent.id, 0), seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.keep_alive, IF(seed.type = 'catalog', 'lucide:ticket', NULL), seed.menu_order, seed.title, 1
FROM lottery_menu_seed seed LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE (seed.parent_name IS NULL OR parent.id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM az_menu m WHERE m.name = seed.name);
INSERT INTO az_menu (del, create_time, pid, type, status, access_code, name, path, component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), COALESCE(parent.id, 0), seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.keep_alive, IF(seed.type = 'catalog', 'lucide:ticket', NULL), seed.menu_order, seed.title, 1
FROM lottery_menu_seed seed LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE (seed.parent_name IS NULL OR parent.id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM az_menu m WHERE m.name = seed.name);
UPDATE az_menu m JOIN lottery_menu_seed seed ON seed.name = m.name
LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
SET m.del = 0, m.pid = COALESCE(parent.id, 0), m.type = seed.type, m.status = 1,
    m.access_code = seed.access_code, m.path = seed.path, m.component = seed.component,
    m.title = seed.title, m.keep_alive = seed.keep_alive, m.built_in = 1;

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time) VALUES
    ('admin', 'menu.lottery.title', 'zh-CN', '抽奖管理', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.title', 'en-US', 'Lottery', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.round', 'zh-CN', '抽奖期次', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.round', 'en-US', 'Lottery rounds', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.create', 'zh-CN', '创建期次', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.create', 'en-US', 'Create round', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.update', 'zh-CN', '编辑期次', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.update', 'en-US', 'Edit round', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.winners', 'zh-CN', '中奖名单', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.winners', 'en-US', 'Winners', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.enable', 'zh-CN', '启用', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.enable', 'en-US', 'Enable', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.disable', 'zh-CN', '禁用', UTC_TIMESTAMP(6)),
    ('admin', 'menu.lottery.disable', 'en-US', 'Disable', UTC_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE message_key = VALUES(message_key);
DROP TEMPORARY TABLE lottery_permission_seed;
DROP TEMPORARY TABLE lottery_menu_seed;
