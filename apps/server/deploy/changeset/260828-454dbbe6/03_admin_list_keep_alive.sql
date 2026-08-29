-- Admin top-level paged list route caching.
-- Baseline: 454dbbe6d2f1fd6c227d8eafb2ab929ad84f93d1.
-- Requires 02_pending_work.sql in this directory.
-- This changeset is intentionally one-shot and non-idempotent.

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS admin_list_keep_alive_target;
CREATE TEMPORARY TABLE admin_list_keep_alive_target (
    name varchar(320) NOT NULL PRIMARY KEY,
    path varchar(560) NOT NULL,
    component varchar(255) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_list_keep_alive_target (name, path, component)
VALUES
    ('Admin', '/system/admin', '/system/admin/index'),
    ('Announcement', '/content/announcement', '/content/announcement/index'),
    ('Banner', '/content/banner', '/content/banner/index'),
    ('CustomerList', '/customer/list', '/customer/index'),
    ('Deposit', '/customer/deposit', '/finance/deposit/index'),
    ('DepositAmount', '/finance/deposit-amount', '/finance/deposit-amount/index'),
    ('I18nMessage', '/system/i18n-message', '/system/i18n-message/index'),
    ('Image', '/system/image', '/system/image/index'),
    ('Ledger', '/finance/ledger', '/finance/ledger/index'),
    ('Menu', '/system/menu', '/system/menu/index'),
    ('News', '/content/news', '/content/news/index'),
    ('PaymentBank', '/finance/payment-bank', '/finance/payment-bank/index'),
    ('PaymentChannel', '/finance/payment-channel', '/finance/payment-channel/index'),
    ('PaymentTransaction', '/finance/payment-transaction',
     '/finance/payment-transaction/index'),
    ('Permission', '/system/permission', '/system/permission/index'),
    ('Product', '/market-management/product', '/market/product/index'),
    ('ProductCategory', '/market-management/category', '/market/category/index'),
    ('Role', '/system/role', '/system/role/index'),
    ('SettingLog', '/system/setting-log', '/setting-log/index'),
    ('Withdrawal', '/customer/withdrawal', '/finance/withdrawal/index'),
    ('WithdrawalAmount', '/finance/withdrawal-amount',
     '/finance/withdrawal-amount/index');

-- BEGIN PREFLIGHT
DROP TEMPORARY TABLE IF EXISTS admin_list_keep_alive_migration_issue;
CREATE TEMPORARY TABLE admin_list_keep_alive_migration_issue (
    issue_type varchar(64) NOT NULL,
    source_id varchar(320) NOT NULL,
    detail varchar(1000) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_list_keep_alive_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_NOT_FOUND', target.name, 'required menu is unavailable'
FROM admin_list_keep_alive_target target
LEFT JOIN az_menu menu ON menu.name = target.name
WHERE menu.id IS NULL;

INSERT INTO admin_list_keep_alive_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_DELETION_STATE_MISMATCH', target.name,
       CONCAT('expected del=0, actual del=', menu.del)
FROM admin_list_keep_alive_target target
JOIN az_menu menu ON menu.name = target.name
WHERE menu.del <> 0;

INSERT INTO admin_list_keep_alive_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_TYPE_MISMATCH', target.name,
       CONCAT('expected type=menu, actual type=', menu.type)
FROM admin_list_keep_alive_target target
JOIN az_menu menu ON menu.name = target.name
WHERE menu.type <> 'menu';

INSERT INTO admin_list_keep_alive_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_STATUS_MISMATCH', target.name,
       CONCAT('expected status=1, actual status=', menu.status)
FROM admin_list_keep_alive_target target
JOIN az_menu menu ON menu.name = target.name
WHERE menu.status <> 1;

INSERT INTO admin_list_keep_alive_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_PATH_MISMATCH', target.name,
       CONCAT('expected path=', target.path, ', actual path=',
              COALESCE(menu.path, '<null>'))
FROM admin_list_keep_alive_target target
JOIN az_menu menu ON menu.name = target.name
WHERE NOT (menu.path <=> target.path);

INSERT INTO admin_list_keep_alive_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_COMPONENT_MISMATCH', target.name,
       CONCAT('expected component=', target.component, ', actual component=',
              COALESCE(menu.component, '<null>'))
FROM admin_list_keep_alive_target target
JOIN az_menu menu ON menu.name = target.name
WHERE NOT (menu.component <=> target.component);

INSERT INTO admin_list_keep_alive_migration_issue (
    issue_type, source_id, detail
)
SELECT 'TARGET_ALREADY_EXISTS', target.name,
       CONCAT('expected keep_alive=0, actual keep_alive=', menu.keep_alive)
FROM admin_list_keep_alive_target target
JOIN az_menu menu ON menu.name = target.name
WHERE menu.keep_alive <> 0;

SELECT issue_type, source_id, detail
FROM admin_list_keep_alive_migration_issue
ORDER BY issue_type, source_id;

DROP TEMPORARY TABLE IF EXISTS admin_list_keep_alive_migration_gate;
CREATE TEMPORARY TABLE admin_list_keep_alive_migration_gate (
    issue_count bigint NOT NULL,
    CONSTRAINT ck_admin_list_keep_alive_migration_gate
        CHECK (issue_count = 0)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_list_keep_alive_migration_gate (issue_count)
SELECT COUNT(*) FROM admin_list_keep_alive_migration_issue;

DROP TEMPORARY TABLE admin_list_keep_alive_migration_gate;
DROP TEMPORARY TABLE admin_list_keep_alive_migration_issue;
-- END PREFLIGHT

UPDATE az_menu menu
JOIN admin_list_keep_alive_target target ON target.name = menu.name
SET menu.keep_alive = 1,
    menu.update_time = UTC_TIMESTAMP(6);

DROP TEMPORARY TABLE admin_list_keep_alive_target;
