-- Issues #68 and #69 production upgrade from the qint_0909_1 schema baseline.
--
-- Run this script while the application is stopped and after taking a backup.
-- Select the target database in the mysql client; this script deliberately has
-- no USE statement so that the operator must choose the production database.
-- After this succeeds, clear sys:admin:menu-access-codes:* and
-- sys:admin:menu-routes:* from the deployment Redis before restarting the app.
-- The script is idempotent on the resulting schema and does not infer agents
-- from real_customer. Existing and new Customers default to non-agent until an
-- authorized Admin changes the classification.
-- If the earlier draft already created last_active_time, the column is renamed
-- in place so its recorded values are retained and no duplicate time remains.

SET NAMES utf8mb4;

-- Fail before the first DDL when the selected database is not compatible with
-- the inspected qint_0909_1 baseline or an earlier partial migration has an
-- incompatible column definition.
DROP TEMPORARY TABLE IF EXISTS issue_68_upgrade_precondition;
CREATE TEMPORARY TABLE issue_68_upgrade_precondition (
    check_value tinyint NOT NULL
);

INSERT INTO issue_68_upgrade_precondition (check_value)
SELECT CASE
           WHEN DATABASE() IS NOT NULL
            AND EXISTS (
                SELECT 1
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'real_customer'
                   AND column_type = 'tinyint(1)'
                   AND is_nullable = 'NO'
            )
            AND (
                SELECT COUNT(*)
                  FROM information_schema.tables
                 WHERE table_schema = DATABASE()
                   AND table_name IN (
                       'az_permission',
                       'az_menu',
                       'az_role',
                       'az_role_permission',
                       'az_role_menu',
                       'sys_i18n',
                       'nv_setting'
                   )
            ) = 7
            AND EXISTS (
                SELECT 1
                  FROM az_menu
                 WHERE name = 'CustomerList'
                   AND type = 'menu'
                   AND del = 0
            )
            AND EXISTS (
                SELECT 1
                  FROM az_role
                 WHERE code = 'customer:account:manage'
                   AND del = 0
            )
            AND NOT EXISTS (
                SELECT 1
                  FROM az_menu
                 WHERE access_code = 'customer:agent:update'
                   AND name <> 'CustomerUpdateAgent'
            )
            AND (
                NOT EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'agent'
                )
                OR EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'agent'
                       AND column_type = 'tinyint(1)'
                       AND is_nullable = 'NO'
                       AND column_default = '0'
                )
            )
            AND (
                NOT EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'active_time'
                )
                OR EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'active_time'
                       AND column_type = 'datetime(6)'
                       AND is_nullable = 'YES'
                )
            )
            AND (
                NOT EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'last_active_time'
                )
                OR EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'last_active_time'
                       AND column_type = 'datetime(6)'
                       AND is_nullable = 'YES'
                )
            )
            AND NOT (
                EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'active_time'
                )
                AND EXISTS (
                    SELECT 1
                      FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'nv_customer'
                       AND column_name = 'last_active_time'
                )
            )
           THEN 1
           ELSE NULL
       END;

DROP TEMPORARY TABLE issue_68_upgrade_precondition;

SET @issue_68_agent_exists := (
    SELECT COUNT(*)
      FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'nv_customer'
       AND column_name = 'agent'
);
SET @issue_68_active_time_exists := (
    SELECT COUNT(*)
      FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'nv_customer'
       AND column_name = 'active_time'
);
SET @issue_68_legacy_active_time_exists := (
    SELECT COUNT(*)
      FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'nv_customer'
       AND column_name = 'last_active_time'
);
SET @issue_68_customer_ddl := CASE
    WHEN @issue_68_agent_exists = 0
     AND @issue_68_active_time_exists = 0
     AND @issue_68_legacy_active_time_exists = 1
    THEN 'ALTER TABLE nv_customer
            ADD COLUMN agent tinyint(1) NOT NULL DEFAULT 0
                COMMENT ''是否为代理 Customer'' AFTER real_customer,
            CHANGE COLUMN last_active_time active_time datetime(6) DEFAULT NULL
                COMMENT ''最近离线到在线转换时间（UTC）'''
    WHEN @issue_68_agent_exists = 0
     AND @issue_68_active_time_exists = 0
    THEN 'ALTER TABLE nv_customer
            ADD COLUMN agent tinyint(1) NOT NULL DEFAULT 0
                COMMENT ''是否为代理 Customer'' AFTER real_customer,
            ADD COLUMN active_time datetime(6) DEFAULT NULL
                COMMENT ''最近离线到在线转换时间（UTC）'' AFTER active_city'
    WHEN @issue_68_agent_exists = 0
    THEN 'ALTER TABLE nv_customer
            ADD COLUMN agent tinyint(1) NOT NULL DEFAULT 0
                COMMENT ''是否为代理 Customer'' AFTER real_customer'
    WHEN @issue_68_active_time_exists = 0
     AND @issue_68_legacy_active_time_exists = 1
    THEN 'ALTER TABLE nv_customer
            CHANGE COLUMN last_active_time active_time datetime(6) DEFAULT NULL
                COMMENT ''最近离线到在线转换时间（UTC）'''
    WHEN @issue_68_active_time_exists = 0
    THEN 'ALTER TABLE nv_customer
            ADD COLUMN active_time datetime(6) DEFAULT NULL
                COMMENT ''最近离线到在线转换时间（UTC）'' AFTER active_city'
    ELSE 'DO 0'
END;

PREPARE issue_68_customer_statement FROM @issue_68_customer_ddl;
EXECUTE issue_68_customer_statement;
DEALLOCATE PREPARE issue_68_customer_statement;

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

UPDATE az_permission
   SET del = 0,
       name = 'POST:/customer/agent/update',
       target_identifier = '/customer/agent/update',
       target_qualifier = 'POST',
       public_access = 0,
       built_in = 1,
       update_time = UTC_TIMESTAMP(6)
 WHERE code = 'POST:/customer/agent/update';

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

UPDATE az_menu menu
JOIN az_menu parent
  ON parent.name = 'CustomerList'
 AND parent.del = 0
   SET menu.del = 0,
       menu.pid = parent.id,
       menu.type = 'button',
       menu.status = 1,
       menu.access_code = 'customer:agent:update',
       menu.path = NULL,
       menu.component = NULL,
       menu.keep_alive = 0,
       menu.icon = NULL,
       menu.`order` = 5,
       menu.title = 'menu.customer.updateAgent',
       menu.built_in = 1,
       menu.update_time = UTC_TIMESTAMP(6)
 WHERE menu.name = 'CustomerUpdateAgent';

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

COMMIT;

-- Missing THIRD_PARTY_SUPPORT_SCRIPT_URL is the canonical unconfigured state.
-- The application inserts it, with a Setting Log, when an Admin first saves a
-- URL and deletes it when the Admin clears the optional integration.

DROP TEMPORARY TABLE IF EXISTS issue_68_upgrade_result;
CREATE TEMPORARY TABLE issue_68_upgrade_result (
    check_value tinyint NOT NULL
);

INSERT INTO issue_68_upgrade_result (check_value)
SELECT CASE
           WHEN EXISTS (
                SELECT 1
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'agent'
                   AND column_type = 'tinyint(1)'
                   AND is_nullable = 'NO'
                   AND column_default = '0'
            )
            AND EXISTS (
                SELECT 1
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'active_time'
                   AND column_type = 'datetime(6)'
                   AND is_nullable = 'YES'
            )
            AND NOT EXISTS (
                SELECT 1
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'last_active_time'
            )
            AND EXISTS (
                SELECT 1
                  FROM az_role_permission binding
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.code = 'customer:account:manage'
                   AND role.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id
                   AND permission.code = 'POST:/customer/agent/update'
                   AND permission.del = 0
                 WHERE binding.del = 0
            )
            AND EXISTS (
                SELECT 1
                  FROM az_role_menu binding
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.code = 'customer:account:manage'
                   AND role.del = 0
                  JOIN az_menu menu
                    ON menu.id = binding.menu_id
                   AND menu.name = 'CustomerUpdateAgent'
                   AND menu.del = 0
                 WHERE binding.del = 0
            )
            AND (
                SELECT COUNT(*)
                  FROM sys_i18n
                 WHERE message_key = 'menu.customer.updateAgent'
                   AND locale IN ('en-US', 'zh-CN', 'ha-NG', 'yo-NG')
            ) = 4
           THEN 1
           ELSE NULL
       END;

DROP TEMPORARY TABLE issue_68_upgrade_result;

SELECT column_name,
       column_type,
       is_nullable,
       column_default
  FROM information_schema.columns
 WHERE table_schema = DATABASE()
   AND table_name = 'nv_customer'
   AND column_name IN ('agent', 'active_time')
 ORDER BY ordinal_position;

SELECT role.code AS role_code,
       permission.code AS permission_code,
       menu.name AS menu_name
  FROM az_role role
  JOIN az_role_permission permission_binding
    ON permission_binding.role_id = role.id
   AND permission_binding.del = 0
  JOIN az_permission permission
    ON permission.id = permission_binding.permission_id
   AND permission.code = 'POST:/customer/agent/update'
   AND permission.del = 0
  JOIN az_role_menu menu_binding
    ON menu_binding.role_id = role.id
   AND menu_binding.del = 0
  JOIN az_menu menu
    ON menu.id = menu_binding.menu_id
   AND menu.name = 'CustomerUpdateAgent'
   AND menu.del = 0
 WHERE role.code = 'customer:account:manage'
   AND role.del = 0;

INSERT INTO nv_setting (name, value)
SELECT 'WITHDRAWAL_DAILY_LIMIT', '1'
WHERE NOT EXISTS (SELECT 1 FROM nv_setting WHERE name = 'WITHDRAWAL_DAILY_LIMIT');
