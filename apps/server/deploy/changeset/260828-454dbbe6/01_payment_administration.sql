-- Payment Transaction administration, historical Withdrawal lookup support,
-- and shared Provider callback evidence access.
-- Baseline: 454dbbe6d2f1fd6c227d8eafb2ab929ad84f93d1.
-- Requires 00_customer_statistics_and_support.sql in this directory.
-- This changeset is intentionally one-shot and non-idempotent.

SET NAMES utf8mb4;

-- BEGIN PREFLIGHT
CREATE TEMPORARY TABLE payment_administration_migration_issue (
    issue_type varchar(64) NOT NULL,
    source_id varchar(191) NOT NULL,
    detail varchar(1000) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO payment_administration_migration_issue (
    issue_type, source_id, detail
)
SELECT 'ROLE_NOT_FOUND', required_role.code, 'required role is unavailable'
FROM (
    SELECT 'finance:manager' AS code
    UNION ALL SELECT 'withdrawal:manager'
) required_role
LEFT JOIN az_role role
  ON role.code = required_role.code
 AND role.del = 0
WHERE role.id IS NULL;

INSERT INTO payment_administration_migration_issue (
    issue_type, source_id, detail
)
SELECT 'MENU_NOT_FOUND', required_menu.name, 'required menu is unavailable'
FROM (
    SELECT 'Finance' AS name
    UNION ALL SELECT 'Customer'
    UNION ALL SELECT 'ProviderCallbackLog'
    UNION ALL SELECT 'ProviderCallbackPayload'
) required_menu
LEFT JOIN az_menu menu
  ON menu.name = required_menu.name
 AND menu.del = 0
WHERE menu.id IS NULL;

INSERT INTO payment_administration_migration_issue (
    issue_type, source_id, detail
)
SELECT 'PERMISSION_NOT_FOUND', required_permission.code,
       'required permission is unavailable'
FROM (
    SELECT 'POST:/provider-callback-log/page' AS code
    UNION ALL SELECT 'POST:/provider-callback-log/payload/{id}'
) required_permission
LEFT JOIN az_permission permission
  ON permission.code = required_permission.code
 AND permission.del = 0
WHERE permission.id IS NULL;

INSERT INTO payment_administration_migration_issue (
    issue_type, source_id, detail
)
SELECT 'TARGET_ALREADY_EXISTS', target_name, target_type
FROM (
    SELECT code AS target_name, 'permission' AS target_type
    FROM az_permission
    WHERE code = 'POST:/payment-transaction/page'
    UNION ALL
    SELECT name, 'menu'
    FROM az_menu
    WHERE name = 'PaymentTransaction'
    UNION ALL
    SELECT message_key, 'i18n message'
    FROM sys_i18n
    WHERE message_key = 'menu.finance.paymentTransaction.title'
    UNION ALL
    SELECT DISTINCT CONCAT(table_name, '.', index_name), 'index'
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND (
          (table_name = 'nv_payment_transaction'
           AND index_name IN (
               'idx_payment_provider_transaction_no',
               'idx_payment_initiated'))
          OR (table_name = 'nv_payment_provider_bank_code'
              AND index_name = 'idx_payment_provider_bank_code_value')
      )
) existing_target;

SELECT issue_type, source_id, detail
FROM payment_administration_migration_issue
ORDER BY issue_type, source_id;

CREATE TEMPORARY TABLE payment_administration_migration_gate (
    issue_count bigint NOT NULL,
    CONSTRAINT ck_payment_administration_migration_gate
        CHECK (issue_count = 0)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO payment_administration_migration_gate (issue_count)
SELECT COUNT(*) FROM payment_administration_migration_issue;

DROP TEMPORARY TABLE payment_administration_migration_gate;
DROP TEMPORARY TABLE payment_administration_migration_issue;
-- END PREFLIGHT

ALTER TABLE nv_payment_transaction
    ADD KEY idx_payment_provider_transaction_no (provider_transaction_no, id),
    ADD KEY idx_payment_initiated (initiated_at, id);

ALTER TABLE nv_payment_provider_bank_code
    ADD KEY idx_payment_provider_bank_code_value (
        bank_code, payment_bank_id, provider
    );

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
VALUES (
    0, UTC_TIMESTAMP(6), NULL,
    'POST:/payment-transaction/page', 'POST:/payment-transaction/page',
    '/payment-transaction/page', 'POST', 0, 1
);

SET @finance_manager_role_id := (
    SELECT id FROM az_role
    WHERE code = 'finance:manager' AND del = 0
    LIMIT 1
);
SET @withdrawal_manager_role_id := (
    SELECT id FROM az_role
    WHERE code = 'withdrawal:manager' AND del = 0
    LIMIT 1
);
SET @customer_menu_id := (
    SELECT id FROM az_menu
    WHERE name = 'Customer' AND del = 0
    LIMIT 1
);
SET @finance_menu_id := (
    SELECT id FROM az_menu
    WHERE name = 'Finance' AND del = 0
    LIMIT 1
);

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, @finance_manager_role_id, permission.id
FROM az_permission permission
WHERE permission.code = 'POST:/payment-transaction/page';

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, @withdrawal_manager_role_id, permission.id
FROM az_permission permission
WHERE permission.code IN (
    'POST:/provider-callback-log/page',
    'POST:/provider-callback-log/payload/{id}'
);

UPDATE az_menu
SET pid = @customer_menu_id,
    update_time = UTC_TIMESTAMP(6)
WHERE name IN ('ProviderCallbackLog', 'ProviderCallbackPayload')
  AND del = 0;

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name,
    path, component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
VALUES (
    0, UTC_TIMESTAMP(6), NULL, @finance_menu_id, 'menu', 1, NULL,
    'PaymentTransaction', '/finance/payment-transaction',
    '/finance/payment-transaction/index', 0, 0, 'lucide:receipt-text', 60,
    'menu.finance.paymentTransaction.title', 1
);

SET @payment_transaction_menu_id := LAST_INSERT_ID();

INSERT INTO az_role_menu (
    del, create_time, update_time, role_id, menu_id
)
VALUES (
    0, UTC_TIMESTAMP(6), NULL,
    @finance_manager_role_id, @payment_transaction_menu_id
);

INSERT INTO az_role_menu (
    del, create_time, update_time, role_id, menu_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, @withdrawal_manager_role_id, menu.id
FROM az_menu menu
WHERE menu.name IN ('ProviderCallbackLog', 'ProviderCallbackPayload')
  AND menu.del = 0;

INSERT INTO sys_i18n (
    category, message_key, locale, i18n_value, create_time
)
VALUES
    ('admin', 'menu.finance.paymentTransaction.title', 'en-US',
     'Payment Transactions', UTC_TIMESTAMP(6)),
    ('admin', 'menu.finance.paymentTransaction.title', 'ha-NG',
     'Mu''amalan biyan kuɗi', UTC_TIMESTAMP(6)),
    ('admin', 'menu.finance.paymentTransaction.title', 'yo-NG',
     'Àwọn ìṣòwò ìsanwó', UTC_TIMESTAMP(6)),
    ('admin', 'menu.finance.paymentTransaction.title', 'zh-CN',
     '支付交易', UTC_TIMESTAMP(6));
