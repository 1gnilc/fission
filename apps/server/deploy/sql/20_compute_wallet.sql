-- Compute Wallet resources; execute before the final role catalog.
SET NAMES utf8mb4;
CREATE TABLE IF NOT EXISTS nv_compute_wallet_record (
    id bigint NOT NULL AUTO_INCREMENT,
    customer_id bigint NOT NULL,
    type varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs NOT NULL,
    amount decimal(23,6) NOT NULL,
    balance_before decimal(23,6) NOT NULL,
    balance_after decimal(23,6) NOT NULL,
    settlement_date date DEFAULT NULL,
    settlement_balance decimal(23,6) DEFAULT NULL,
    earning_rate decimal(4,2) DEFAULT NULL,
    create_time datetime(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_compute_wallet_settlement (customer_id, settlement_date),
    KEY idx_compute_wallet_history (customer_id, create_time, id),
    CONSTRAINT ck_compute_wallet_amount CHECK (amount >= 0 AND amount = ROUND(amount, 2)),
    CONSTRAINT ck_compute_wallet_balances CHECK (balance_before >= 0 AND balance_after >= 0),
    CONSTRAINT ck_compute_wallet_record CHECK (
        (type IN ('TRANSFER_IN', 'TRANSFER_OUT') AND amount > 0 AND settlement_date IS NULL AND settlement_balance IS NULL AND earning_rate IS NULL)
        OR (type = 'EARNING' AND settlement_date IS NOT NULL AND settlement_balance IS NOT NULL AND settlement_balance >= 0 AND earning_rate IS NOT NULL AND earning_rate >= 0 AND earning_rate < 100)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO nv_setting (name, value)
SELECT 'COMPUTE_WALLET_EARNING_TIERS',
       CONCAT('[{"minimumBalance":"0.00","dailyEarningRate":"', value, '"}]')
FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_RATE'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO nv_setting (name, value) VALUES ('COMPUTE_WALLET_EARNING_TIERS', '[]')
ON DUPLICATE KEY UPDATE name = VALUES(name);
DELETE FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_RATE';
CREATE TEMPORARY TABLE compute_wallet_permission_seed (
    target varchar(255) NOT NULL PRIMARY KEY,
    public_access tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO compute_wallet_permission_seed (target, public_access) VALUES
    ('/compute-wallet/summary', 0),
    ('/compute-wallet/store', 0),
    ('/compute-wallet/take-out', 0),
    ('/compute-wallet/records', 0),
    ('/compute-wallet-admin/page', 0),
    ('/compute-wallet-admin/settings', 0),
    ('/compute-wallet-admin/settings/update', 0);
INSERT INTO az_permission (del, create_time, code, name, target_identifier, target_qualifier, public_access, built_in)
SELECT 0, UTC_TIMESTAMP(6), CONCAT('POST:', seed.target), CONCAT('POST:', seed.target), seed.target, 'POST', seed.public_access, 1
FROM compute_wallet_permission_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_permission p WHERE p.code = CONCAT('POST:', seed.target));
UPDATE az_permission p JOIN compute_wallet_permission_seed seed ON p.code = CONCAT('POST:', seed.target)
SET p.del = 0, p.public_access = seed.public_access, p.built_in = 1,
    p.target_identifier = seed.target, p.target_qualifier = 'POST';

-- The independent Compute Wallet directory is created before its children.
INSERT INTO az_menu (del, create_time, pid, type, status, name, path, title, icon, `order`, built_in)
SELECT 0, UTC_TIMESTAMP(6), 0, 'catalog', 1, 'ComputeWallet', '/compute-wallet', 'menu.computeWallet.title', 'lucide:cpu', 21, 1
WHERE NOT EXISTS (SELECT 1 FROM az_menu WHERE name = 'ComputeWallet');
UPDATE az_menu m SET m.pid = 0, m.type = 'catalog', m.path = '/compute-wallet', m.title = 'menu.computeWallet.title', m.icon = 'lucide:cpu', m.built_in = 1
WHERE m.name = 'ComputeWallet';

DROP TEMPORARY TABLE IF EXISTS compute_wallet_menu_seed;
CREATE TEMPORARY TABLE compute_wallet_menu_seed (
    name varchar(255) NOT NULL PRIMARY KEY, parent_name varchar(255), type varchar(16) NOT NULL,
    access_code varchar(255), path varchar(255), component varchar(255), title varchar(255) NOT NULL,
    icon varchar(255), keep_alive tinyint NOT NULL DEFAULT 0, menu_order int NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO compute_wallet_menu_seed (name, parent_name, type, access_code, path, component, title, icon, keep_alive, menu_order) VALUES
    ('ComputeWalletRecords', 'ComputeWallet', 'menu', NULL, '/compute-wallet/records', '/compute-wallet/records/index', 'menu.computeWallet.records', 'lucide:history', 1, 9),
    ('ComputeWalletSetting', 'ComputeWallet', 'menu', NULL, '/compute-wallet/settings', '/compute-wallet/settings/index', 'menu.computeWallet.setting', 'lucide:cpu', 0, 9),
    ('ComputeWalletSettingUpdate', 'ComputeWalletSetting', 'button', 'compute-wallet:setting:update', NULL, NULL, 'menu.computeWallet.update', NULL, 0, 1);
INSERT INTO az_menu (del, create_time, pid, type, status, access_code, name, path, component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), COALESCE(parent.id, 0), seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.keep_alive, seed.icon, seed.menu_order, seed.title, 1
FROM compute_wallet_menu_seed seed LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE (seed.parent_name IS NULL OR parent.id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM az_menu m WHERE m.name = seed.name);
INSERT INTO az_menu (del, create_time, pid, type, status, access_code, name, path, component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), COALESCE(parent.id, 0), seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.keep_alive, seed.icon, seed.menu_order, seed.title, 1
FROM compute_wallet_menu_seed seed LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE (seed.parent_name IS NULL OR parent.id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM az_menu m WHERE m.name = seed.name);
UPDATE az_menu m JOIN compute_wallet_menu_seed seed ON seed.name = m.name
LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
SET m.del = 0, m.pid = COALESCE(parent.id, 0), m.type = seed.type, m.status = 1,
    m.access_code = seed.access_code, m.path = seed.path, m.component = seed.component,
    m.title = seed.title, m.icon = seed.icon, m.keep_alive = seed.keep_alive, m.built_in = 1;


INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time) VALUES
    ('admin', 'menu.computeWallet.title', 'zh-CN', '算力钱包', UTC_TIMESTAMP(6)),
    ('admin', 'menu.computeWallet.title', 'en-US', 'Compute Wallet', UTC_TIMESTAMP(6)),
    ('admin', 'menu.computeWallet.records', 'zh-CN', '算力钱包记录', UTC_TIMESTAMP(6)),
    ('admin', 'menu.computeWallet.records', 'en-US', 'Compute Wallet records', UTC_TIMESTAMP(6)),
    ('admin', 'menu.computeWallet.setting', 'zh-CN', '算力钱包设置', UTC_TIMESTAMP(6)),
    ('admin', 'menu.computeWallet.setting', 'en-US', 'Compute Wallet settings', UTC_TIMESTAMP(6)),
    ('admin', 'menu.computeWallet.update', 'zh-CN', '更新算力钱包设置', UTC_TIMESTAMP(6)),
    ('admin', 'menu.computeWallet.update', 'en-US', 'Update Compute Wallet settings', UTC_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE message_key = VALUES(message_key);
DROP TEMPORARY TABLE compute_wallet_permission_seed;
DROP TEMPORARY TABLE compute_wallet_menu_seed;
