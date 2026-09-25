-- Add manual bank synchronization to the existing Payment Bank management role.
-- Run after the current schema upgrades, before deploying the matching Server/Admin.
-- Back up and stop writes first; select the database via mysql, without --force.
-- Safe to repeat. Does not assign roles to users or modify payment data.
-- Clear sys:admin:menu-access-codes:* and sys:admin:menu-routes:* before restart.
SET NAMES utf8mb4;
CREATE TEMPORARY TABLE payment_bank_sync_precondition (
    valid tinyint NOT NULL CHECK (valid = 1)
);
INSERT INTO payment_bank_sync_precondition
SELECT IF(
    EXISTS (SELECT 1 FROM az_menu WHERE name = 'PaymentBank' AND type = 'menu' AND del = 0)
    AND EXISTS (SELECT 1 FROM az_role WHERE code = 'finance:payment-bank:manage' AND built_in = 1 AND del = 0),
    1, 0
);
DROP TEMPORARY TABLE payment_bank_sync_precondition;

START TRANSACTION;
INSERT INTO az_permission
    (del, create_time, update_time, code, name, target_identifier, target_qualifier, public_access, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, 'POST:/payment-bank/synchronize', 'POST:/payment-bank/synchronize',
       '/payment-bank/synchronize', 'POST', 0, 1
WHERE NOT EXISTS (SELECT 1 FROM az_permission WHERE code = 'POST:/payment-bank/synchronize');

INSERT INTO az_menu
    (del, create_time, update_time, pid, type, status, access_code, name, path,
     component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, 'button', 1, 'finance:payment-bank:synchronize',
       'PaymentBankSynchronize', NULL, NULL, 0, 0, 0, NULL, 4, 'menu.finance.paymentBank.synchronize', 1
FROM az_menu parent
WHERE parent.name = 'PaymentBank' AND parent.del = 0
  AND NOT EXISTS (SELECT 1 FROM az_menu WHERE name = 'PaymentBankSynchronize');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', 'menu.finance.paymentBank.synchronize', seed.locale, seed.label, UTC_TIMESTAMP(6)
FROM (
    SELECT 'en-US' AS locale, 'Synchronize payment banks' AS label
    UNION ALL SELECT 'zh-CN', '同步支付银行'
    UNION ALL SELECT 'ha-NG', 'Synchronize payment banks'
    UNION ALL SELECT 'yo-NG', 'Synchronize payment banks'
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n message
    WHERE message.message_key = 'menu.finance.paymentBank.synchronize'
      AND message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM az_role role
JOIN az_permission permission ON permission.code = 'POST:/payment-bank/synchronize' AND permission.del = 0
WHERE role.code = 'finance:payment-bank:manage' AND role.del = 0
  AND NOT EXISTS (SELECT 1 FROM az_role_permission binding
                  WHERE binding.role_id = role.id AND binding.permission_id = permission.id AND binding.del = 0);

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM az_role role
JOIN az_menu menu ON menu.name = 'PaymentBankSynchronize' AND menu.del = 0
WHERE role.code = 'finance:payment-bank:manage' AND role.del = 0
  AND NOT EXISTS (SELECT 1 FROM az_role_menu binding
                  WHERE binding.role_id = role.id AND binding.menu_id = menu.id AND binding.del = 0);
COMMIT;
