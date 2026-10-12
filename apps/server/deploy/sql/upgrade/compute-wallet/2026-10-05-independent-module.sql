-- Move wallet administration without changing funds, configuration, or existing permission identities.
SET NAMES utf8mb4;
START TRANSACTION;
UPDATE az_role SET code = 'compute-wallet:record:view'
WHERE code = 'finance:compute-wallet:view' AND built_in = 1;
INSERT INTO az_role (del, create_time, code, name, remark, built_in)
VALUES (0, UTC_TIMESTAMP(6), 'compute-wallet:setting:manage', '算力钱包规则管理', '算力钱包规则管理能力', 1)
ON DUPLICATE KEY UPDATE code = VALUES(code);
INSERT INTO az_user_role (del, create_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), binding.user_id, target.id
FROM az_user_role binding JOIN az_role source ON source.id = binding.role_id
JOIN az_role target ON target.code = 'compute-wallet:setting:manage' AND target.del = 0
WHERE binding.del = 0 AND source.code = 'setting:payment-withdrawal:manage' AND source.del = 0
AND NOT EXISTS (SELECT 1 FROM az_user_role existing WHERE existing.user_id = binding.user_id AND existing.role_id = target.id AND existing.del = 0);
UPDATE az_permission SET code = 'POST:/compute-wallet-admin/settings', name = 'POST:/compute-wallet-admin/settings', target_identifier = '/compute-wallet-admin/settings'
WHERE code = 'POST:/setting/compute-wallet';
UPDATE az_permission SET code = 'POST:/compute-wallet-admin/settings/update', name = 'POST:/compute-wallet-admin/settings/update', target_identifier = '/compute-wallet-admin/settings/update'
WHERE code = 'POST:/setting/compute-wallet/update';
INSERT INTO az_menu (del, create_time, pid, type, status, name, path, title, icon, `order`, built_in)
SELECT 0, UTC_TIMESTAMP(6), 0, 'catalog', 1, 'ComputeWallet', '/compute-wallet', 'menu.computeWallet.title', 'lucide:cpu', 21, 1
WHERE NOT EXISTS (SELECT 1 FROM az_menu WHERE name = 'ComputeWallet');
UPDATE az_menu menu JOIN az_menu parent ON parent.name = 'ComputeWallet' AND parent.del = 0
SET menu.pid = parent.id, menu.path = '/compute-wallet/records', menu.component = '/compute-wallet/records/index'
WHERE menu.name = 'ComputeWalletRecords';
UPDATE az_menu menu JOIN az_menu parent ON parent.name = 'ComputeWallet' AND parent.del = 0
SET menu.pid = parent.id, menu.path = '/compute-wallet/settings', menu.component = '/compute-wallet/settings/index'
WHERE menu.name = 'ComputeWalletSetting';
UPDATE az_menu SET access_code = 'compute-wallet:setting:update' WHERE name = 'ComputeWalletSettingUpdate';
INSERT INTO az_role_permission (del, create_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), role.id, permission.id
FROM az_role role JOIN az_permission permission ON permission.code IN ('POST:/compute-wallet-admin/settings','POST:/compute-wallet-admin/settings/update') AND permission.del = 0
WHERE role.code = 'compute-wallet:setting:manage' AND role.del = 0
AND NOT EXISTS (SELECT 1 FROM az_role_permission existing WHERE existing.role_id = role.id AND existing.permission_id = permission.id AND existing.del = 0);
INSERT INTO az_role_menu (del, create_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), role.id, menu.id FROM az_role role
JOIN az_menu menu ON menu.name IN ('ComputeWallet','ComputeWalletSetting','ComputeWalletSettingUpdate') AND menu.del = 0
WHERE role.code = 'compute-wallet:setting:manage' AND role.del = 0
AND NOT EXISTS (SELECT 1 FROM az_role_menu existing WHERE existing.role_id = role.id AND existing.menu_id = menu.id AND existing.del = 0);
-- Custom Roles keep their permission IDs and gain only the new required ancestor.
INSERT INTO az_role_menu (del, create_time, role_id, menu_id)
SELECT DISTINCT 0, UTC_TIMESTAMP(6), binding.role_id, parent.id
FROM az_role_menu binding JOIN az_menu leaf ON leaf.id = binding.menu_id
JOIN az_menu parent ON parent.name = 'ComputeWallet' AND parent.del = 0
WHERE binding.del = 0 AND leaf.name IN ('ComputeWalletRecords','ComputeWalletSetting','ComputeWalletSettingUpdate')
AND NOT EXISTS (SELECT 1 FROM az_role_menu existing WHERE existing.role_id = binding.role_id AND existing.menu_id = parent.id AND existing.del = 0);
DELETE binding FROM az_role_permission binding JOIN az_role role ON role.id = binding.role_id
JOIN az_permission permission ON permission.id = binding.permission_id
WHERE role.code = 'setting:payment-withdrawal:manage' AND role.built_in = 1
AND permission.code IN ('POST:/compute-wallet-admin/settings','POST:/compute-wallet-admin/settings/update');
DELETE binding FROM az_role_menu binding JOIN az_role role ON role.id = binding.role_id
JOIN az_menu menu ON menu.id = binding.menu_id
WHERE (role.code = 'setting:payment-withdrawal:manage' AND role.built_in = 1 AND menu.name IN ('ComputeWallet','ComputeWalletSetting','ComputeWalletSettingUpdate'))
OR (role.code = 'compute-wallet:record:view' AND role.built_in = 1 AND menu.name = 'Finance');
INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time) VALUES
('admin','menu.computeWallet.title','zh-CN','算力钱包',UTC_TIMESTAMP(6)),
('admin','menu.computeWallet.title','en-US','Compute Wallet',UTC_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE message_key = VALUES(message_key);
COMMIT;
