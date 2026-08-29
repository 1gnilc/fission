-- Customer classification, durable activity, registration-region warning,
-- and Operational Statistics administration.
-- Baseline: 454dbbe6d2f1fd6c227d8eafb2ab929ad84f93d1.
-- This changeset is intentionally one-shot and non-idempotent.

SET NAMES utf8mb4;

-- BEGIN PREFLIGHT
CREATE TEMPORARY TABLE customer_statistics_migration_issue (
    issue_type varchar(64) NOT NULL,
    source_id varchar(191) NOT NULL,
    detail varchar(1000) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_statistics_migration_issue (
    issue_type, source_id, detail
)
SELECT 'ADMIN_BASELINE_MISMATCH', 'statistics:viewer',
       CONCAT('expected=4,actual=', COUNT(*))
FROM sys_admin
WHERE username IN ('admin', 'qi176531', 'qi298743', 'qi1767643')
  AND del = 0
HAVING COUNT(*) <> 4;

INSERT INTO customer_statistics_migration_issue (
    issue_type, source_id, detail
)
SELECT 'ROLE_NOT_FOUND', required_role.code, 'required role is unavailable'
FROM (
    SELECT 'customer:manager' AS code
) required_role
LEFT JOIN az_role role
  ON role.code = required_role.code
 AND role.del = 0
WHERE role.id IS NULL;

INSERT INTO customer_statistics_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_NOT_FOUND', 'CustomerList', 'required menu is unavailable'
WHERE NOT EXISTS (
    SELECT 1 FROM az_menu WHERE name = 'CustomerList' AND del = 0
);

INSERT INTO customer_statistics_migration_issue (
    issue_type, source_id, detail
)
SELECT 'TARGET_ALREADY_EXISTS', target_name, target_type
FROM (
    SELECT 'nv_customer.real_customer' AS target_name, 'column' AS target_type
    WHERE EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'nv_customer'
          AND column_name = 'real_customer'
    )
    UNION ALL
    SELECT 'nv_customer_activity_hour', 'table'
    WHERE EXISTS (
        SELECT 1
        FROM information_schema.tables
        WHERE table_schema = DATABASE()
          AND table_name = 'nv_customer_activity_hour'
    )
    UNION ALL
    SELECT DISTINCT CONCAT(table_name, '.', index_name), 'index'
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND (
          (table_name = 'nv_payment_sub_transaction'
           AND index_name = 'idx_payment_sub_transaction_statistics')
          OR (table_name = 'nv_withdrawal'
              AND index_name = 'idx_withdrawal_paid_statistics')
          OR (table_name = 'nv_customer_product_ledger'
              AND index_name = 'idx_product_ledger_earning_statistics')
      )
    UNION ALL
    SELECT name, 'setting'
    FROM nv_setting
    WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES'
    UNION ALL
    SELECT code, 'permission'
    FROM az_permission
    WHERE code IN (
        'POST:/customer/team/page',
        'POST:/customer/real-customer/update',
        'POST:/statistics/overview',
        'POST:/statistics/range'
    )
    UNION ALL
    SELECT code, 'role'
    FROM az_role
    WHERE code = 'statistics:viewer'
    UNION ALL
    SELECT name, 'menu'
    FROM az_menu
    WHERE name = 'CustomerUpdateRealCustomer'
    UNION ALL
    SELECT message_key, 'i18n message'
    FROM sys_i18n
    WHERE message_key = 'menu.customer.updateRealCustomer'
) existing_target;

SELECT issue_type, source_id, detail
FROM customer_statistics_migration_issue
ORDER BY issue_type, source_id;

CREATE TEMPORARY TABLE customer_statistics_migration_gate (
    issue_count bigint NOT NULL,
    CONSTRAINT ck_customer_statistics_migration_gate
        CHECK (issue_count = 0)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_statistics_migration_gate (issue_count)
SELECT COUNT(*) FROM customer_statistics_migration_issue;

DROP TEMPORARY TABLE customer_statistics_migration_gate;
DROP TEMPORARY TABLE customer_statistics_migration_issue;
-- END PREFLIGHT

ALTER TABLE nv_customer
    ADD COLUMN real_customer tinyint(1) NOT NULL DEFAULT 1
        COMMENT '是否为参与运营统计的真实 Customer' AFTER status,
    ADD KEY idx_customer_real_created (real_customer, create_time, id);

CREATE TABLE nv_customer_activity_hour (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Customer Activity Hour ID',
    create_time datetime(6) NOT NULL COMMENT '首次记录时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    active_hour datetime(6) NOT NULL COMMENT '活动发生的 UTC 整点小时',
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_activity_hour (customer_id, active_hour),
    KEY idx_customer_activity_hour (active_hour, customer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Customer 每小时活动事实';

ALTER TABLE nv_payment_sub_transaction
    ADD KEY idx_payment_sub_transaction_statistics (
        outcome, payment_type, create_time, transaction_no, id
    );

ALTER TABLE nv_withdrawal
    ADD KEY idx_withdrawal_paid_statistics (
        status, paid_time, customer_id, id
    );

ALTER TABLE nv_customer_product_ledger
    ADD KEY idx_product_ledger_earning_statistics (
        type, del, create_time, customer_id, id
    );

INSERT INTO nv_setting (name, value)
VALUES ('NORMAL_REGISTRATION_COUNTRY_CODES', '[]');

INSERT INTO az_role (
    del, create_time, update_time, code, name, remark, built_in
)
VALUES (
    0, UTC_TIMESTAMP(6), NULL, 'statistics:viewer',
    '数据统计查看员', '查看运营统计数据', 1
);

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
VALUES
    (0, UTC_TIMESTAMP(6), NULL,
     'POST:/customer/team/page', 'POST:/customer/team/page',
     '/customer/team/page', 'POST', 0, 1),
    (0, UTC_TIMESTAMP(6), NULL,
     'POST:/customer/real-customer/update',
     'POST:/customer/real-customer/update',
     '/customer/real-customer/update', 'POST', 0, 1),
    (0, UTC_TIMESTAMP(6), NULL,
     'POST:/statistics/overview', 'POST:/statistics/overview',
     '/statistics/overview', 'POST', 0, 1),
    (0, UTC_TIMESTAMP(6), NULL,
     'POST:/statistics/range', 'POST:/statistics/range',
     '/statistics/range', 'POST', 0, 1);

SET @customer_manager_role_id := (
    SELECT id FROM az_role
    WHERE code = 'customer:manager' AND del = 0
    LIMIT 1
);
SET @statistics_viewer_role_id := (
    SELECT id FROM az_role
    WHERE code = 'statistics:viewer' AND del = 0
    LIMIT 1
);

UPDATE az_role
SET remark = '查询 Customer 并管理凭据、访问状态和真实客户分类',
    update_time = UTC_TIMESTAMP(6)
WHERE id = @customer_manager_role_id;

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, @customer_manager_role_id, permission.id
FROM az_permission permission
WHERE permission.code IN (
    'POST:/customer/team/page',
    'POST:/customer/real-customer/update'
);

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, @statistics_viewer_role_id, permission.id
FROM az_permission permission
WHERE permission.code IN (
    'POST:/statistics/overview',
    'POST:/statistics/range'
);

SET @customer_list_menu_id := (
    SELECT id FROM az_menu
    WHERE name = 'CustomerList' AND del = 0
    LIMIT 1
);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name,
    path, component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
VALUES (
    0, UTC_TIMESTAMP(6), NULL, @customer_list_menu_id, 'button', 1,
    'customer:real-customer:update', 'CustomerUpdateRealCustomer',
    NULL, NULL, 0, 0, NULL, 4, 'menu.customer.updateRealCustomer', 1
);

SET @customer_real_menu_id := LAST_INSERT_ID();

INSERT INTO az_role_menu (
    del, create_time, update_time, role_id, menu_id
)
VALUES (0, UTC_TIMESTAMP(6), NULL,
        @customer_manager_role_id, @customer_real_menu_id);

INSERT INTO az_user_role (
    del, create_time, update_time, user_id, role_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, @statistics_viewer_role_id
FROM sys_admin admin
WHERE admin.username IN ('admin', 'qi176531', 'qi298743', 'qi1767643')
  AND admin.del = 0;

UPDATE sys_admin
SET home_path = '/dashboard',
    update_time = UTC_TIMESTAMP(6)
WHERE username IN ('admin', 'qi176531', 'qi298743', 'qi1767643')
  AND del = 0
  AND home_path <> '/dashboard';

INSERT INTO sys_i18n (
    category, message_key, locale, i18n_value, create_time
)
VALUES
    ('admin', 'menu.customer.updateRealCustomer', 'en-US',
     'Change real customer classification', UTC_TIMESTAMP(6)),
    ('admin', 'menu.customer.updateRealCustomer', 'ha-NG',
     'Canja rabe-raben kwastoma na gaske', UTC_TIMESTAMP(6)),
    ('admin', 'menu.customer.updateRealCustomer', 'yo-NG',
     'Yí ìsọ̀rí oníbàárà gidi padà', UTC_TIMESTAMP(6)),
    ('admin', 'menu.customer.updateRealCustomer', 'zh-CN',
     '修改真实客户', UTC_TIMESTAMP(6));
