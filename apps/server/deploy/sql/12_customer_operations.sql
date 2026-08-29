-- Customer self-service, Customer administration, Team, and Setting RBAC resources.
-- Depends on scripts 01 through 11.

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS customer_operation_role_seed;
CREATE TEMPORARY TABLE customer_operation_role_seed (
    code varchar(255) NOT NULL,
    name varchar(255) NOT NULL,
    remark varchar(500) DEFAULT NULL,
    PRIMARY KEY (code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_operation_role_seed (code, name, remark)
VALUES
    ('setting:manager', '设置管理员', '管理 Setting 并查询审计日志'),
    ('customer:manager', '客户管理员',
     '查询 Customer 并管理凭据、访问状态和真实客户分类');

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.name, seed.remark, 1
FROM customer_operation_role_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_role current_role WHERE current_role.code = seed.code);

UPDATE az_role current_role
JOIN customer_operation_role_seed seed ON seed.code = current_role.code
SET current_role.del = 0,
    current_role.name = seed.name,
    current_role.remark = seed.remark,
    current_role.built_in = 1,
    current_role.update_time = UTC_TIMESTAMP(6);

DROP TEMPORARY TABLE IF EXISTS customer_operation_permission_seed;

DROP TEMPORARY TABLE IF EXISTS customer_operation_permission_rename;
CREATE TEMPORARY TABLE customer_operation_permission_rename (
    old_code varchar(255) NOT NULL,
    new_code varchar(255) NOT NULL,
    new_target_identifier varchar(500) NOT NULL,
    PRIMARY KEY (old_code),
    UNIQUE KEY uk_new_code (new_code)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

INSERT INTO customer_operation_permission_rename
    (old_code, new_code, new_target_identifier)
VALUES
    ('GET:/customer/team/overview',
     'POST:/team-customer/overview', '/team-customer/overview'),
    ('POST:/customer/team/members/page',
     'POST:/team-customer/page', '/team-customer/page'),
    ('GET:/customer/{id}',
     'GET:/customer/info/{id}', '/customer/info/{id}'),
    ('GET:/setting/registration',
     'POST:/setting/reg', '/setting/reg'),
    ('POST:/setting/registration/update',
     'POST:/setting/reg/update', '/setting/reg/update');

UPDATE az_permission old_permission
JOIN customer_operation_permission_rename route_rename
  ON route_rename.old_code = old_permission.code
LEFT JOIN az_permission new_permission
  ON new_permission.code = route_rename.new_code
SET old_permission.code = route_rename.new_code,
    old_permission.name = route_rename.new_code,
    old_permission.target_identifier = route_rename.new_target_identifier,
    old_permission.update_time = UTC_TIMESTAMP(6)
WHERE new_permission.id IS NULL;

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, old_binding.role_id, new_permission.id
FROM customer_operation_permission_rename route_rename
JOIN az_permission old_permission ON old_permission.code = route_rename.old_code
JOIN az_permission new_permission ON new_permission.code = route_rename.new_code
JOIN az_role_permission old_binding ON old_binding.permission_id = old_permission.id
WHERE old_binding.del = 0
  AND NOT EXISTS (
      SELECT 1
      FROM az_role_permission new_binding
      WHERE new_binding.role_id = old_binding.role_id
        AND new_binding.permission_id = new_permission.id
        AND new_binding.del = 0
  );

UPDATE az_role_permission old_binding
JOIN az_permission old_permission ON old_permission.id = old_binding.permission_id
JOIN customer_operation_permission_rename route_rename
  ON route_rename.old_code = old_permission.code
SET old_binding.del = 1,
    old_binding.update_time = UTC_TIMESTAMP(6)
WHERE old_binding.del = 0;

UPDATE az_permission old_permission
JOIN customer_operation_permission_rename route_rename
  ON route_rename.old_code = old_permission.code
SET old_permission.del = 1,
    old_permission.update_time = UTC_TIMESTAMP(6)
WHERE old_permission.del = 0;

DROP TEMPORARY TABLE customer_operation_permission_rename;

DROP TEMPORARY TABLE IF EXISTS customer_operation_menu_rename;
CREATE TEMPORARY TABLE customer_operation_menu_rename (
    old_name varchar(255) NOT NULL,
    new_name varchar(255) NOT NULL,
    PRIMARY KEY (old_name),
    UNIQUE KEY uk_new_name (new_name)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

INSERT INTO customer_operation_menu_rename (old_name, new_name)
VALUES
    ('RegistrationSetting', 'RegSetting'),
    ('RegistrationSettingUpdate', 'RegSettingUpdate');

UPDATE az_menu old_menu
JOIN customer_operation_menu_rename menu_rename ON menu_rename.old_name = old_menu.name
LEFT JOIN az_menu new_menu ON new_menu.name = menu_rename.new_name
SET old_menu.name = menu_rename.new_name
WHERE new_menu.id IS NULL;

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, old_binding.role_id, new_menu.id
FROM customer_operation_menu_rename menu_rename
JOIN az_menu old_menu ON old_menu.name = menu_rename.old_name
JOIN az_menu new_menu ON new_menu.name = menu_rename.new_name AND new_menu.del = 0
JOIN az_role_menu old_binding ON old_binding.menu_id = old_menu.id AND old_binding.del = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM az_role_menu new_binding
    WHERE new_binding.role_id = old_binding.role_id
      AND new_binding.menu_id = new_menu.id
      AND new_binding.del = 0
);

UPDATE az_role_menu old_binding
JOIN az_menu old_menu ON old_menu.id = old_binding.menu_id
JOIN customer_operation_menu_rename menu_rename ON menu_rename.old_name = old_menu.name
SET old_binding.del = 1,
    old_binding.update_time = UTC_TIMESTAMP(6)
WHERE old_binding.del = 0;

UPDATE az_menu old_menu
JOIN customer_operation_menu_rename menu_rename ON menu_rename.old_name = old_menu.name
SET old_menu.del = 1,
    old_menu.update_time = UTC_TIMESTAMP(6)
WHERE old_menu.del = 0;

DROP TEMPORARY TABLE customer_operation_menu_rename;

-- Remove only the retired Finance workspace identified by its legacy child.
-- The current Finance catalog is owned by 17_customer_finance_permissions.sql
-- and must survive repeated deployment runs.
DROP TEMPORARY TABLE IF EXISTS customer_operation_obsolete_menu_ids;
CREATE TEMPORARY TABLE customer_operation_obsolete_menu_ids (
    id bigint NOT NULL PRIMARY KEY
);

INSERT INTO customer_operation_obsolete_menu_ids (id)
WITH RECURSIVE obsolete_menu_tree AS (
    SELECT id
    FROM az_menu
    WHERE name = 'Finance'
      AND EXISTS (
          SELECT 1
          FROM az_menu legacy_child
          WHERE legacy_child.pid = az_menu.id
            AND legacy_child.name = 'DepositOperations'
            AND legacy_child.del = 0
      )
    UNION ALL
    SELECT child.id
    FROM az_menu child
    JOIN obsolete_menu_tree parent ON parent.id = child.pid
)
SELECT id
FROM obsolete_menu_tree;

UPDATE az_role_menu binding
JOIN customer_operation_obsolete_menu_ids obsolete ON obsolete.id = binding.menu_id
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE binding.del = 0;

UPDATE az_menu menu
JOIN customer_operation_obsolete_menu_ids obsolete ON obsolete.id = menu.id
SET menu.del = 1,
    menu.status = 0,
    menu.update_time = UTC_TIMESTAMP(6)
WHERE menu.del = 0;

DROP TEMPORARY TABLE customer_operation_obsolete_menu_ids;

-- A page menu cannot own child pages. Replace the former root Customer page
-- with a catalog identity before adding Customer List and finance records.
DROP TEMPORARY TABLE IF EXISTS customer_operation_replaced_customer_menu;
CREATE TEMPORARY TABLE customer_operation_replaced_customer_menu (
    id bigint NOT NULL PRIMARY KEY
);

INSERT INTO customer_operation_replaced_customer_menu (id)
SELECT id
FROM az_menu
WHERE name = 'Customer'
  AND type <> 'catalog';

UPDATE az_role_menu binding
JOIN customer_operation_replaced_customer_menu replaced
  ON replaced.id = binding.menu_id
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE binding.del = 0;

UPDATE az_menu menu
JOIN customer_operation_replaced_customer_menu replaced ON replaced.id = menu.id
SET menu.del = 1,
    menu.status = 0,
    menu.name = CONCAT(menu.name, '_del_', menu.id),
    menu.path = CASE
        WHEN menu.path IS NULL THEN NULL
        ELSE CONCAT(menu.path, '_del_', menu.id)
    END,
    menu.update_time = UTC_TIMESTAMP(6);

DROP TEMPORARY TABLE customer_operation_replaced_customer_menu;

CREATE TEMPORARY TABLE customer_operation_permission_seed (
    code varchar(255) NOT NULL,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(255) NOT NULL,
    role_code varchar(255) NOT NULL,
    PRIMARY KEY (code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_operation_permission_seed
    (code, target_identifier, target_qualifier, role_code)
VALUES
    ('POST:/setting/reg', '/setting/reg', 'POST', 'setting:manager'),
    ('POST:/setting/reg/update', '/setting/reg/update', 'POST', 'setting:manager'),
    ('POST:/setting/log/page', '/setting/log/page', 'POST', 'setting:manager'),
    ('POST:/customer/profile/update', '/customer/profile/update', 'POST', 'customer'),
    ('POST:/customer/password/update', '/customer/password/update', 'POST', 'customer'),
    ('POST:/customer/payment-password/update', '/customer/payment-password/update', 'POST', 'customer'),
    ('POST:/team-customer/overview', '/team-customer/overview', 'POST', 'customer'),
    ('POST:/team-customer/page', '/team-customer/page', 'POST', 'customer'),
    ('POST:/customer/page', '/customer/page', 'POST', 'customer:manager'),
    ('GET:/customer/info/{id}', '/customer/info/{id}', 'GET', 'customer:manager'),
    ('POST:/customer/team/page', '/customer/team/page', 'POST', 'customer:manager'),
    ('POST:/customer/password/replace', '/customer/password/replace', 'POST', 'customer:manager'),
    ('POST:/customer/payment-password/reset', '/customer/payment-password/reset', 'POST', 'customer:manager'),
    ('POST:/customer/status/update', '/customer/status/update', 'POST', 'customer:manager'),
    ('POST:/customer/real-customer/update',
     '/customer/real-customer/update', 'POST', 'customer:manager');

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, 0, 1
FROM customer_operation_permission_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM az_permission current_permission
    WHERE current_permission.code = seed.code
);

UPDATE az_permission current_permission
JOIN customer_operation_permission_seed seed ON seed.code = current_permission.code
SET current_permission.del = 0,
    current_permission.name = seed.code,
    current_permission.target_identifier = seed.target_identifier,
    current_permission.target_qualifier = seed.target_qualifier,
    current_permission.public_access = 0,
    current_permission.built_in = 1,
    current_permission.update_time = UTC_TIMESTAMP(6);

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM customer_operation_permission_seed seed
JOIN az_role role ON role.code = seed.role_code AND role.del = 0
JOIN az_permission permission ON permission.code = seed.code AND permission.del = 0
WHERE NOT EXISTS (
    SELECT 1 FROM az_role_permission binding
    WHERE binding.role_id = role.id
      AND binding.permission_id = permission.id
      AND binding.del = 0
);

DROP TEMPORARY TABLE IF EXISTS customer_operation_menu_seed;
CREATE TEMPORARY TABLE customer_operation_menu_seed (
    name varchar(255) NOT NULL,
    parent_name varchar(255) NOT NULL,
    type varchar(16) NOT NULL,
    access_code varchar(255) DEFAULT NULL,
    path varchar(500) DEFAULT NULL,
    component varchar(255) DEFAULT NULL,
    icon varchar(255) DEFAULT NULL,
    keep_alive tinyint(1) NOT NULL DEFAULT 0,
    menu_order int NOT NULL,
    title varchar(255) NOT NULL,
    role_code varchar(255) NOT NULL,
    PRIMARY KEY (name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_operation_menu_seed
    (name, parent_name, type, access_code, path, component, icon,
     menu_order, title, role_code)
VALUES
    ('RegSetting', 'System', 'menu', NULL, '/system/reg-setting',
     '/setting/index', 'lucide:gift', 70, 'menu.system.regSetting.title', 'setting:manager'),
    ('RegSettingUpdate', 'RegSetting', 'button',
     'setting:reg:update', NULL, NULL, NULL, 1,
     'menu.system.regSetting.update', 'setting:manager'),
    ('SettingLog', 'System', 'menu', NULL, '/system/setting-log',
     '/setting-log/index', 'lucide:scroll-text', 80,
     'menu.system.settingLog.title', 'setting:manager'),
    ('Customer', 'ROOT', 'catalog', NULL, '/customer',
     'BasicLayout', 'lucide:contact-round', 10,
     'menu.customer.title', 'customer:manager'),
    ('CustomerList', 'Customer', 'menu', NULL, '/customer/list',
     '/customer/index', 'lucide:users', 10,
     'menu.customer.list.title', 'customer:manager'),
    ('CustomerReplacePassword', 'CustomerList', 'button',
     'customer:password:replace', NULL, NULL, NULL, 1,
     'menu.customer.replacePassword', 'customer:manager'),
    ('CustomerResetPaymentPassword', 'CustomerList', 'button',
     'customer:payment-password:reset', NULL, NULL, NULL, 2,
     'menu.customer.resetPaymentPassword', 'customer:manager'),
    ('CustomerUpdateStatus', 'CustomerList', 'button',
     'customer:status:update', NULL, NULL, NULL, 3,
     'menu.customer.updateStatus', 'customer:manager'),
    ('CustomerUpdateRealCustomer', 'CustomerList', 'button',
     'customer:real-customer:update', NULL, NULL, NULL, 4,
     'menu.customer.updateRealCustomer', 'customer:manager');

UPDATE customer_operation_menu_seed
SET keep_alive = 1
WHERE name IN ('SettingLog', 'CustomerList');

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, 0, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM customer_operation_menu_seed seed
WHERE seed.parent_name = 'ROOT'
  AND NOT EXISTS (SELECT 1 FROM az_menu current_menu WHERE current_menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM customer_operation_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.parent_name <> 'ROOT'
  AND seed.type <> 'button'
  AND NOT EXISTS (SELECT 1 FROM az_menu current_menu WHERE current_menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM customer_operation_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.type = 'button'
  AND NOT EXISTS (SELECT 1 FROM az_menu current_menu WHERE current_menu.name = seed.name);

UPDATE az_menu current_menu
JOIN customer_operation_menu_seed seed ON seed.name = current_menu.name
LEFT JOIN az_menu parent
  ON parent.name = seed.parent_name
 AND parent.del = 0
SET current_menu.del = 0,
    current_menu.pid = CASE WHEN seed.parent_name = 'ROOT' THEN 0 ELSE parent.id END,
    current_menu.type = seed.type,
    current_menu.status = 1,
    current_menu.access_code = seed.access_code,
    current_menu.path = seed.path,
    current_menu.component = seed.component,
    current_menu.keep_alive = seed.keep_alive,
    current_menu.icon = seed.icon,
    current_menu.`order` = seed.menu_order,
    current_menu.title = seed.title,
    current_menu.built_in = 1,
    current_menu.update_time = UTC_TIMESTAMP(6)
WHERE seed.parent_name = 'ROOT'
   OR parent.id IS NOT NULL;

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM az_role role
JOIN customer_operation_menu_seed seed ON seed.role_code = role.code
JOIN az_menu menu ON menu.name = seed.name AND menu.del = 0
WHERE role.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id = role.id
        AND binding.menu_id = menu.id
        AND binding.del = 0
  );

UPDATE az_role_menu binding
JOIN az_role role ON role.id = binding.role_id
JOIN az_menu menu ON menu.id = binding.menu_id
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE role.code = 'customer:manager'
  AND menu.name = 'System'
  AND binding.del = 0;

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM az_role role
JOIN az_menu menu ON menu.name = 'System' AND menu.del = 0
WHERE role.code = 'setting:manager'
  AND role.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id = role.id
        AND binding.menu_id = menu.id
        AND binding.del = 0
  );

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
FROM sys_admin admin
JOIN az_role role ON role.code IN ('setting:manager', 'customer:manager') AND role.del = 0
WHERE admin.username = 'admin'
  AND admin.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_user_role binding
      WHERE binding.user_id = admin.user_id
        AND binding.role_id = role.id
        AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS customer_operation_i18n_seed;
CREATE TEMPORARY TABLE customer_operation_i18n_seed (
    message_key varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    locale varchar(20) NOT NULL,
    i18n_value text NOT NULL,
    PRIMARY KEY (message_key, locale)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

UPDATE sys_i18n old_message
LEFT JOIN sys_i18n new_message
  ON new_message.message_key = CASE old_message.message_key
      WHEN 'menu.system.customer.title' THEN 'menu.customer.title'
      WHEN 'menu.system.customer.replacePassword' THEN 'menu.customer.replacePassword'
      WHEN 'menu.system.customer.resetPaymentPassword' THEN 'menu.customer.resetPaymentPassword'
      WHEN 'menu.system.customer.updateStatus' THEN 'menu.customer.updateStatus'
  END
 AND new_message.locale COLLATE utf8mb4_unicode_ci = old_message.locale
SET old_message.message_key = CASE old_message.message_key
    WHEN 'menu.system.customer.title' THEN 'menu.customer.title'
    WHEN 'menu.system.customer.replacePassword' THEN 'menu.customer.replacePassword'
    WHEN 'menu.system.customer.resetPaymentPassword' THEN 'menu.customer.resetPaymentPassword'
    WHEN 'menu.system.customer.updateStatus' THEN 'menu.customer.updateStatus'
END
WHERE old_message.message_key IN (
    'menu.system.customer.title',
    'menu.system.customer.replacePassword',
    'menu.system.customer.resetPaymentPassword',
    'menu.system.customer.updateStatus'
)
  AND new_message.message_key IS NULL;

DELETE old_message
FROM sys_i18n old_message
JOIN sys_i18n new_message
  ON new_message.message_key = CASE old_message.message_key
      WHEN 'menu.system.customer.title' THEN 'menu.customer.title'
      WHEN 'menu.system.customer.replacePassword' THEN 'menu.customer.replacePassword'
      WHEN 'menu.system.customer.resetPaymentPassword' THEN 'menu.customer.resetPaymentPassword'
      WHEN 'menu.system.customer.updateStatus' THEN 'menu.customer.updateStatus'
  END
 AND new_message.locale COLLATE utf8mb4_unicode_ci = old_message.locale
WHERE old_message.message_key IN (
    'menu.system.customer.title',
    'menu.system.customer.replacePassword',
    'menu.system.customer.resetPaymentPassword',
    'menu.system.customer.updateStatus'
);

UPDATE sys_i18n old_message
LEFT JOIN sys_i18n new_message
  ON new_message.message_key = CASE old_message.message_key
      WHEN 'menu.system.registrationSetting.title' THEN 'menu.system.regSetting.title'
      WHEN 'menu.system.registrationSetting.update' THEN 'menu.system.regSetting.update'
  END
 AND new_message.locale COLLATE utf8mb4_unicode_ci = old_message.locale
SET old_message.message_key = CASE old_message.message_key
    WHEN 'menu.system.registrationSetting.title' THEN 'menu.system.regSetting.title'
    WHEN 'menu.system.registrationSetting.update' THEN 'menu.system.regSetting.update'
END
WHERE old_message.message_key IN (
    'menu.system.registrationSetting.title',
    'menu.system.registrationSetting.update'
)
  AND new_message.message_key IS NULL;

DELETE old_message
FROM sys_i18n old_message
JOIN sys_i18n new_message
  ON new_message.message_key = CASE old_message.message_key
      WHEN 'menu.system.registrationSetting.title' THEN 'menu.system.regSetting.title'
      WHEN 'menu.system.registrationSetting.update' THEN 'menu.system.regSetting.update'
  END
 AND new_message.locale COLLATE utf8mb4_unicode_ci = old_message.locale
WHERE old_message.message_key IN (
    'menu.system.registrationSetting.title',
    'menu.system.registrationSetting.update'
);

INSERT INTO customer_operation_i18n_seed (message_key, locale, i18n_value)
VALUES
    ('menu.system.regSetting.title', 'en-US', 'Reg Setting'),
    ('menu.system.regSetting.title', 'zh-CN', '注册设置'),
    ('menu.system.regSetting.update', 'en-US', 'Update reg setting'),
    ('menu.system.regSetting.update', 'zh-CN', '修改注册设置'),
    ('menu.system.settingLog.title', 'en-US', 'Setting Logs'),
    ('menu.system.settingLog.title', 'zh-CN', '设置日志'),
    ('menu.customer.title', 'en-US', 'Customers'),
    ('menu.customer.title', 'zh-CN', '客户管理'),
    ('menu.customer.list.title', 'en-US', 'Customer List'),
    ('menu.customer.list.title', 'zh-CN', '客户列表'),
    ('menu.customer.list.title', 'ha-NG', 'Jerin abokan ciniki'),
    ('menu.customer.list.title', 'yo-NG', 'Àtòjọ àwọn oníbàárà'),
    ('menu.customer.replacePassword', 'en-US', 'Replace customer password'),
    ('menu.customer.replacePassword', 'zh-CN', '重置客户密码'),
    ('menu.customer.resetPaymentPassword', 'en-US', 'Reset customer payment password'),
    ('menu.customer.resetPaymentPassword', 'zh-CN', '重置客户支付密码'),
    ('menu.customer.updateStatus', 'en-US', 'Change customer status'),
    ('menu.customer.updateStatus', 'zh-CN', '修改客户状态'),
    ('menu.customer.updateRealCustomer', 'en-US',
     'Change real customer classification'),
    ('menu.customer.updateRealCustomer', 'zh-CN', '修改真实客户'),
    ('menu.customer.updateRealCustomer', 'ha-NG',
     'Canja rabe-raben kwastoma na gaske'),
    ('menu.customer.updateRealCustomer', 'yo-NG',
     'Yí ìsọ̀rí oníbàárà gidi padà');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', seed.message_key, seed.locale, seed.i18n_value, UTC_TIMESTAMP(6)
FROM customer_operation_i18n_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n current_message
    WHERE current_message.message_key = seed.message_key
      AND current_message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

DROP TEMPORARY TABLE IF EXISTS customer_operation_i18n_seed;
DROP TEMPORARY TABLE IF EXISTS customer_operation_menu_seed;
DROP TEMPORARY TABLE IF EXISTS customer_operation_permission_seed;
DROP TEMPORARY TABLE IF EXISTS customer_operation_role_seed;
