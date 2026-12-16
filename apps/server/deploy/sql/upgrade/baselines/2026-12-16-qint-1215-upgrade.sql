-- qint_1215 production-copy baseline -> team members, VIP levels, product limits and VIP bonuses.
-- MySQL 8.0.37. Select the intended database, stop application writes and take a backup.
-- Run once in a fresh mysql session without --force. DDL commits implicitly.
-- Standalone snapshot of customer/2026-10-18-customer-descendants.sql and
-- vip-level/2026-12-15-vip-levels.sql (including the VIP bonus columns).
-- Do not run those scripts or 2026-12-16-vip-bonus.sql again on this database.
-- Configure all ten rules before the separate VIP experience backfill.
SET NAMES utf8mb4;

SELECT DATABASE() AS target_database, VERSION() AS mysql_version;
CREATE TEMPORARY TABLE qint_1215_precondition (
    valid tinyint NOT NULL,
    CONSTRAINT ck_qint_1215_pre_vip CHECK (valid = 1)
);
INSERT INTO qint_1215_precondition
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
   AND NOT EXISTS (SELECT 1 FROM az_menu
                   WHERE name = 'CustomerTeamMembers' OR path = '/customer/:customerId/team');
DROP TEMPORARY TABLE qint_1215_precondition;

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

-- Read-only reconciliation. Rules must remain empty until the administrator configures them.
SELECT COUNT(*) AS customers, SUM(vip_experience) AS initial_experience FROM nv_customer WHERE del = 0;
SELECT COUNT(*) AS vip_rules FROM nv_vip_level_rule;
SELECT COUNT(*) AS products, MIN(max_active_orders) AS min_limit, MAX(max_active_orders) AS max_limit
FROM nv_product;
SELECT COUNT(*) AS orders, SUM(amount) AS principal, SUM(earned_amount) AS earned, SUM(earning_balance) AS available
FROM nv_customer_product_order WHERE del = 0;
SELECT type, COUNT(*) AS entries, SUM(amount) AS amount, SUM(vip_bonus_amount) AS historical_bonus
FROM nv_customer_product_ledger WHERE del = 0 GROUP BY type ORDER BY type;
