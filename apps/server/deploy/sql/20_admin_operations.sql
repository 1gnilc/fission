-- Narrow business-operation roles and their bootstrap Admin Users.
-- Depends on scripts 01 through 19.

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS admin_operation_role_seed;
CREATE TEMPORARY TABLE admin_operation_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    name varchar(255) NOT NULL,
    remark varchar(500) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_operation_role_seed (code, name, remark)
VALUES
    ('deposit:manager', '客户充值', '查询并处理客户充值记录'),
    ('withdrawal:manager', '客户提现', '查询并处理客户提现记录'),
    ('business-setting:manager', '业务设置管理员',
     '管理注册、支付、提现、推荐层级、设置日志和客户支持设置');

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.name, seed.remark, 1
FROM admin_operation_role_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM az_role role WHERE role.code = seed.code
);

UPDATE az_role role
JOIN admin_operation_role_seed seed ON seed.code = role.code
SET role.del = 0,
    role.name = seed.name,
    role.remark = seed.remark,
    role.built_in = 1,
    role.update_time = UTC_TIMESTAMP(6);

DROP TEMPORARY TABLE IF EXISTS admin_operation_permission_seed;
CREATE TEMPORARY TABLE admin_operation_permission_seed (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_operation_permission_seed (role_code, permission_code)
VALUES
    ('deposit:manager', 'POST:/payment-channel/list'),
    ('deposit:manager', 'POST:/deposit-admin/page'),
    ('deposit:manager', 'POST:/deposit-admin/info/{transactionNo}'),
    ('deposit:manager', 'POST:/deposit-admin/complete/{transactionNo}'),
    ('deposit:manager', 'POST:/provider-callback-log/page'),
    ('deposit:manager', 'POST:/provider-callback-log/payload/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/page'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/info/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/approve/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/reject/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/initiate-transfer/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-failed/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/remark/{id}'),
    ('business-setting:manager', 'POST:/setting/reg'),
    ('business-setting:manager', 'POST:/setting/reg/update'),
    ('business-setting:manager', 'POST:/setting/log/page'),
    ('business-setting:manager', 'POST:/setting/payment'),
    ('business-setting:manager', 'POST:/setting/payment/update'),
    ('business-setting:manager', 'POST:/setting/withdrawal'),
    ('business-setting:manager', 'POST:/setting/withdrawal/update'),
    ('business-setting:manager', 'POST:/setting/referral-level'),
    ('business-setting:manager', 'POST:/setting/referral-level/update'),
    ('business-setting:manager', 'POST:/setting/customer-support/query'),
    ('business-setting:manager', 'POST:/setting/customer-support/update');

UPDATE az_role_permission binding
JOIN az_role role ON role.id = binding.role_id
JOIN az_permission permission ON permission.id = binding.permission_id
LEFT JOIN admin_operation_permission_seed seed
  ON seed.role_code = role.code
 AND seed.permission_code = permission.code
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE role.code IN (
        'deposit:manager',
        'withdrawal:manager',
        'business-setting:manager'
      )
  AND binding.del = 0
  AND seed.permission_code IS NULL;

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM admin_operation_permission_seed seed
JOIN az_role role ON role.code = seed.role_code AND role.del = 0
JOIN az_permission permission
  ON permission.code = seed.permission_code
 AND permission.del = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM az_role_permission binding
    WHERE binding.role_id = role.id
      AND binding.permission_id = permission.id
      AND binding.del = 0
);

DROP TEMPORARY TABLE IF EXISTS admin_operation_menu_seed;
CREATE TEMPORARY TABLE admin_operation_menu_seed (
    role_code varchar(255) NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (role_code, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_operation_menu_seed (role_code, menu_name)
VALUES
    ('deposit:manager', 'Customer'),
    ('deposit:manager', 'Deposit'),
    ('deposit:manager', 'DepositComplete'),
    ('deposit:manager', 'ProviderCallbackLog'),
    ('deposit:manager', 'ProviderCallbackPayload'),
    ('withdrawal:manager', 'Customer'),
    ('withdrawal:manager', 'Withdrawal'),
    ('withdrawal:manager', 'WithdrawalApprove'),
    ('withdrawal:manager', 'WithdrawalReject'),
    ('withdrawal:manager', 'WithdrawalTransfer'),
    ('withdrawal:manager', 'WithdrawalTransferSucceeded'),
    ('withdrawal:manager', 'WithdrawalTransferFailed'),
    ('withdrawal:manager', 'WithdrawalRemark'),
    ('business-setting:manager', 'System'),
    ('business-setting:manager', 'RegSetting'),
    ('business-setting:manager', 'RegSettingUpdate'),
    ('business-setting:manager', 'SettingLog'),
    ('business-setting:manager', 'PaymentSetting'),
    ('business-setting:manager', 'PaymentSettingUpdate'),
    ('business-setting:manager', 'WithdrawalSetting'),
    ('business-setting:manager', 'WithdrawalSettingUpdate'),
    ('business-setting:manager', 'ReferralLevelSetting'),
    ('business-setting:manager', 'ReferralLevelSettingUpdate'),
    ('business-setting:manager', 'CustomerSupportSetting'),
    ('business-setting:manager', 'CustomerSupportSettingUpdate');

UPDATE az_role_menu binding
JOIN az_role role ON role.id = binding.role_id
JOIN az_menu menu ON menu.id = binding.menu_id
LEFT JOIN admin_operation_menu_seed seed
  ON seed.role_code = role.code
 AND seed.menu_name = menu.name
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE role.code IN (
        'deposit:manager',
        'withdrawal:manager',
        'business-setting:manager'
      )
  AND binding.del = 0
  AND seed.menu_name IS NULL;

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM admin_operation_menu_seed seed
JOIN az_role role ON role.code = seed.role_code AND role.del = 0
JOIN az_menu menu ON menu.name = seed.menu_name AND menu.del = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM az_role_menu binding
    WHERE binding.role_id = role.id
      AND binding.menu_id = menu.id
      AND binding.del = 0
);

SET @qi176531_existing_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'qi176531' LIMIT 1
);

INSERT INTO az_user (id, del, create_time, update_time)
SELECT @qi176531_existing_user_id, 0, UTC_TIMESTAMP(6), NULL
WHERE @qi176531_existing_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user WHERE id = @qi176531_existing_user_id
  );

INSERT INTO az_user (del, create_time, update_time)
SELECT 0, UTC_TIMESTAMP(6), NULL
WHERE @qi176531_existing_user_id IS NULL;

SET @qi176531_user_id := COALESCE(@qi176531_existing_user_id, LAST_INSERT_ID());

INSERT INTO sys_admin (
    del, create_time, update_time, user_id, username, password, nickname,
    avatar, description, home_path, status
)
SELECT
    0, UTC_TIMESTAMP(6), NULL, @qi176531_user_id, 'qi176531',
    '$2y$10$J.V81oNdH4p.rr6XG5htbeeDm131bLwRYUOI3kFo1wZJaVx5emA1q',
    'qi176531', NULL, '业务管理员', '/dashboard', 1
WHERE @qi176531_existing_user_id IS NULL;

UPDATE az_user
SET del = 0
WHERE id = @qi176531_user_id
  AND del <> 0;

UPDATE sys_admin
SET del = 0,
    status = 1
WHERE username = 'qi176531'
  AND (del <> 0 OR status <> 1);

SET @qi298743_existing_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'qi298743' LIMIT 1
);

INSERT INTO az_user (id, del, create_time, update_time)
SELECT @qi298743_existing_user_id, 0, UTC_TIMESTAMP(6), NULL
WHERE @qi298743_existing_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user WHERE id = @qi298743_existing_user_id
  );

INSERT INTO az_user (del, create_time, update_time)
SELECT 0, UTC_TIMESTAMP(6), NULL
WHERE @qi298743_existing_user_id IS NULL;

SET @qi298743_user_id := COALESCE(@qi298743_existing_user_id, LAST_INSERT_ID());

INSERT INTO sys_admin (
    del, create_time, update_time, user_id, username, password, nickname,
    avatar, description, home_path, status
)
SELECT
    0, UTC_TIMESTAMP(6), NULL, @qi298743_user_id, 'qi298743',
    '$2y$10$QAJoSdOmzTf5NjoZo3qxQ.sHlOfvZ2t1USkPknyhBgyOk3WFcFFNy',
    'qi298743', NULL, '业务员', '/dashboard', 1
WHERE @qi298743_existing_user_id IS NULL;

UPDATE az_user
SET del = 0
WHERE id = @qi298743_user_id
  AND del <> 0;

UPDATE sys_admin
SET del = 0,
    status = 1
WHERE username = 'qi298743'
  AND (del <> 0 OR status <> 1);

DROP TEMPORARY TABLE IF EXISTS admin_operation_user_role_seed;
CREATE TEMPORARY TABLE admin_operation_user_role_seed (
    username varchar(255) NOT NULL,
    role_code varchar(255) NOT NULL,
    PRIMARY KEY (username, role_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_operation_user_role_seed (username, role_code)
VALUES
    ('admin', 'deposit:manager'),
    ('admin', 'withdrawal:manager'),
    ('admin', 'business-setting:manager'),
    ('qi176531', 'admin'),
    ('qi176531', 'customer:manager'),
    ('qi176531', 'finance:manager'),
    ('qi176531', 'content:manager'),
    ('qi176531', 'market:manager'),
    ('qi176531', 'business-setting:manager'),
    ('qi298743', 'admin'),
    ('qi298743', 'customer:manager'),
    ('qi298743', 'deposit:manager'),
    ('qi298743', 'withdrawal:manager');

UPDATE az_user_role binding
JOIN sys_admin admin ON admin.user_id = binding.user_id
JOIN az_role role ON role.id = binding.role_id
LEFT JOIN admin_operation_user_role_seed seed
  ON seed.username = admin.username
 AND seed.role_code = role.code
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE admin.username IN ('qi176531', 'qi298743')
  AND binding.del = 0
  AND seed.role_code IS NULL;

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
FROM admin_operation_user_role_seed seed
JOIN sys_admin admin ON admin.username = seed.username AND admin.del = 0
JOIN az_role role ON role.code = seed.role_code AND role.del = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM az_user_role binding
    WHERE binding.user_id = admin.user_id
      AND binding.role_id = role.id
      AND binding.del = 0
);

DROP TEMPORARY TABLE admin_operation_user_role_seed;
DROP TEMPORARY TABLE admin_operation_menu_seed;
DROP TEMPORARY TABLE admin_operation_permission_seed;
DROP TEMPORARY TABLE admin_operation_role_seed;
