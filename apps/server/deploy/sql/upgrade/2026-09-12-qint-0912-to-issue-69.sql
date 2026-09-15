-- Issues #68–#69: production upgrade from the inspected qint_0912 baseline.
-- Baseline inspected on 2026-09-12: MySQL 8.0.37, 1,998 Customers.
-- Stop the application and back up the target database before execution.
-- Select the database through the mysql client; do not use --force.
-- This script has no USE statement and does not change Customer classifications,
-- balances, transactions, authored content, existing Settings, or user-role grants.
-- Existing Customers start as non-agents; historical active times stay unknown.
-- After success, clear sys:admin:menu-access-codes:* and sys:admin:menu-routes:*
-- in the deployment Redis before restarting the application.

SET NAMES utf8mb4;

-- Validate the inspected baseline (or the completed upgrade) before any DDL.
CREATE TEMPORARY TABLE qint_0912_upgrade_precondition (
    valid tinyint NOT NULL,
    CONSTRAINT ck_qint_0912_upgrade_baseline CHECK (valid = 1)
);

INSERT INTO qint_0912_upgrade_precondition (valid)
SELECT IF(
    DATABASE() IS NOT NULL
    AND EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
           AND column_name = 'real_customer' AND column_type = 'tinyint(1)'
           AND is_nullable = 'NO'
    )
    AND EXISTS (
        SELECT 1 FROM az_menu
         WHERE name = 'CustomerList' AND type = 'menu' AND del = 0
    )
    AND EXISTS (
        SELECT 1 FROM az_role
         WHERE code = 'customer:account:manage' AND del = 0
    )
    AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
           AND column_name = 'last_active_time'
    )
    AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
           AND column_name = 'agent'
           AND (column_type <> 'tinyint(1)' OR is_nullable <> 'NO'
                OR NOT (column_default <=> '0'))
    )
    AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
           AND column_name = 'active_time'
           AND (column_type <> 'datetime(6)' OR is_nullable <> 'YES')
    ),
    1, 0
);

DROP TEMPORARY TABLE qint_0912_upgrade_precondition;

SET @qint_0912_agent_exists := (
    SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
       AND column_name = 'agent'
);
SET @qint_0912_active_time_exists := (
    SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
       AND column_name = 'active_time'
);
SET @qint_0912_customer_ddl := CASE
    WHEN @qint_0912_agent_exists = 0 AND @qint_0912_active_time_exists = 0
    THEN 'ALTER TABLE nv_customer
            ADD COLUMN agent tinyint(1) NOT NULL DEFAULT 0
                COMMENT ''是否为代理 Customer'' AFTER real_customer,
            ADD COLUMN active_time datetime(6) DEFAULT NULL
                COMMENT ''最近离线到在线转换时间（UTC）'' AFTER active_city'
    WHEN @qint_0912_agent_exists = 0
    THEN 'ALTER TABLE nv_customer
            ADD COLUMN agent tinyint(1) NOT NULL DEFAULT 0
                COMMENT ''是否为代理 Customer'' AFTER real_customer'
    WHEN @qint_0912_active_time_exists = 0
    THEN 'ALTER TABLE nv_customer
            ADD COLUMN active_time datetime(6) DEFAULT NULL
                COMMENT ''最近离线到在线转换时间（UTC）'' AFTER active_city'
    ELSE 'DO 0'
END;

PREPARE qint_0912_customer_statement FROM @qint_0912_customer_ddl;
EXECUTE qint_0912_customer_statement;
DEALLOCATE PREPARE qint_0912_customer_statement;

START TRANSACTION;

INSERT INTO az_permission (
    del,
    create_time,
    update_time,
    code,
    name,
    target_identifier,
    target_qualifier,
    public_access,
    built_in
)
SELECT
    0,
    UTC_TIMESTAMP(6),
    NULL,
    'POST:/customer/agent/update',
    'POST:/customer/agent/update',
    '/customer/agent/update',
    'POST',
    0,
    1
WHERE NOT EXISTS (
    SELECT 1
      FROM az_permission
     WHERE code = 'POST:/customer/agent/update'
);

INSERT INTO az_menu (
    del,
    create_time,
    update_time,
    pid,
    type,
    status,
    access_code,
    name,
    path,
    component,
    affix_tab,
    hide_in_menu,
    keep_alive,
    icon,
    `order`,
    title,
    built_in
)
SELECT
    0,
    UTC_TIMESTAMP(6),
    NULL,
    parent.id,
    'button',
    1,
    'customer:agent:update',
    'CustomerUpdateAgent',
    NULL,
    NULL,
    0,
    0,
    0,
    NULL,
    5,
    'menu.customer.updateAgent',
    1
  FROM az_menu parent
 WHERE parent.name = 'CustomerList'
   AND parent.del = 0
   AND NOT EXISTS (
       SELECT 1
         FROM az_menu
        WHERE name = 'CustomerUpdateAgent'
   );

INSERT INTO sys_i18n (
    category,
    message_key,
    locale,
    i18n_value,
    create_time
)
SELECT seed.category,
       seed.message_key,
       seed.locale,
       seed.i18n_value,
       UTC_TIMESTAMP(6)
  FROM (
      SELECT 'admin' AS category,
             'menu.customer.updateAgent' AS message_key,
             'en-US' AS locale,
             'Change agent classification' AS i18n_value
      UNION ALL
      SELECT 'admin', 'menu.customer.updateAgent', 'zh-CN', '修改代理标识'
      UNION ALL
      SELECT 'admin', 'menu.customer.updateAgent', 'ha-NG',
             'Canja rabe-raben agent'
      UNION ALL
      SELECT 'admin', 'menu.customer.updateAgent', 'yo-NG',
             'Yí ìsọ̀rí agent padà'
  ) seed
 WHERE NOT EXISTS (
       SELECT 1
         FROM sys_i18n message
        WHERE message.message_key = seed.message_key
          AND message.locale COLLATE utf8mb4_unicode_ci = seed.locale
 );

INSERT INTO az_role_permission (
    del,
    create_time,
    update_time,
    role_id,
    permission_id
)
SELECT 0,
       UTC_TIMESTAMP(6),
       NULL,
       role.id,
       permission.id
  FROM az_role role
  JOIN az_permission permission
    ON permission.code = 'POST:/customer/agent/update'
   AND permission.del = 0
 WHERE role.code = 'customer:account:manage'
   AND role.del = 0
   AND NOT EXISTS (
       SELECT 1
         FROM az_role_permission binding
        WHERE binding.role_id = role.id
          AND binding.permission_id = permission.id
          AND binding.del = 0
   );

INSERT INTO az_role_menu (
    del,
    create_time,
    update_time,
    role_id,
    menu_id
)
SELECT 0,
       UTC_TIMESTAMP(6),
       NULL,
       role.id,
       menu.id
  FROM az_role role
  JOIN az_menu menu
    ON menu.name = 'CustomerUpdateAgent'
   AND menu.del = 0
 WHERE role.code = 'customer:account:manage'
   AND role.del = 0
   AND NOT EXISTS (
       SELECT 1
         FROM az_role_menu binding
        WHERE binding.role_id = role.id
          AND binding.menu_id = menu.id
          AND binding.del = 0
   );

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_DAILY_LIMIT', '1'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_DAILY_LIMIT'
);

COMMIT;

-- THIRD_PARTY_SUPPORT_SCRIPT_URL remains absent until an Admin configures it.
-- Do not infer agent identities or fabricate historical active_time values.

SELECT column_name, column_type, is_nullable, column_default
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'nv_customer'
   AND column_name IN ('agent', 'active_time')
 ORDER BY ordinal_position;

SELECT name, value FROM nv_setting WHERE name = 'WITHDRAWAL_DAILY_LIMIT';
