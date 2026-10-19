SET NAMES utf8mb4;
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
