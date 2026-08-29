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
    ('deposit:operator', '客户充值操作员', '处理客户充值记录但不查看支付通道配置'),
    ('payment-channel:viewer', '支付通道查看员', '仅查看支付通道列表'),
    ('withdrawal:manager', '客户提现', '查询并处理客户提现记录'),
    ('business-setting:manager', '业务设置管理员',
     '管理注册、支付、提现、工作计划、推荐层级、设置日志和客户支持设置'),
    ('customer-ledger:viewer', '客户账本查看员', '查看客户余额账本'),
    ('statistics:viewer', '数据统计查看员', '查看运营统计数据');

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

DROP TEMPORARY TABLE IF EXISTS statistics_permission_seed;
CREATE TEMPORARY TABLE statistics_permission_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(255) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO statistics_permission_seed (
    code, target_identifier, target_qualifier
)
VALUES
    ('POST:/statistics/overview', '/statistics/overview', 'POST'),
    ('POST:/statistics/range', '/statistics/range', 'POST');

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, 0, 1
FROM statistics_permission_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM az_permission permission WHERE permission.code = seed.code
);

UPDATE az_permission permission
JOIN statistics_permission_seed seed ON seed.code = permission.code
SET permission.del = 0,
    permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = seed.target_qualifier,
    permission.public_access = 0,
    permission.built_in = 1,
    permission.update_time = UTC_TIMESTAMP(6);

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
    ('deposit:manager', 'POST:/deposit-admin/query-order/{transactionNo}'),
    ('deposit:manager', 'POST:/provider-callback-log/page'),
    ('deposit:manager', 'POST:/provider-callback-log/payload/{id}'),
    ('deposit:manager', 'POST:/payment-transaction/data/{id}'),
    ('deposit:operator', 'POST:/deposit-admin/page'),
    ('deposit:operator', 'POST:/deposit-admin/info/{transactionNo}'),
    ('deposit:operator', 'POST:/deposit-admin/complete/{transactionNo}'),
    ('deposit:operator', 'POST:/deposit-admin/query-order/{transactionNo}'),
    ('deposit:operator', 'POST:/provider-callback-log/page'),
    ('deposit:operator', 'POST:/provider-callback-log/payload/{id}'),
    ('deposit:operator', 'POST:/payment-transaction/data/{id}'),
    ('payment-channel:viewer', 'POST:/payment-channel/list'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/pending-count'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/page'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/info/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/approve/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/reject/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/initiate-transfer/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/transfer-channels/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/retry-transfer/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-failed/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/terminate-transfer/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/recipient/{id}'),
    ('withdrawal:manager', 'POST:/provider-callback-log/page'),
    ('withdrawal:manager', 'POST:/provider-callback-log/payload/{id}'),
    ('withdrawal:manager', 'POST:/payment-transaction/data/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/remark/{id}'),
    ('business-setting:manager', 'POST:/setting/reg'),
    ('business-setting:manager', 'POST:/setting/reg/update'),
    ('business-setting:manager', 'POST:/setting/log/page'),
    ('business-setting:manager', 'POST:/setting/payment'),
    ('business-setting:manager', 'POST:/setting/payment/update'),
    ('business-setting:manager', 'POST:/setting/withdrawal'),
    ('business-setting:manager', 'POST:/setting/withdrawal/update'),
    ('business-setting:manager', 'POST:/setting/work'),
    ('business-setting:manager', 'POST:/setting/work/update'),
    ('business-setting:manager', 'POST:/setting/referral-level'),
    ('business-setting:manager', 'POST:/setting/referral-level/update'),
    ('business-setting:manager', 'POST:/setting/customer-support/query'),
    ('business-setting:manager', 'POST:/setting/customer-support/update'),
    ('customer-ledger:viewer', 'POST:/customer-ledger-admin/page'),
    ('statistics:viewer', 'POST:/statistics/overview'),
    ('statistics:viewer', 'POST:/statistics/range');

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
        'deposit:operator',
        'payment-channel:viewer',
        'withdrawal:manager',
        'business-setting:manager',
        'customer-ledger:viewer',
        'statistics:viewer'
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
    ('deposit:manager', 'PaymentTransactionData'),
    ('deposit:operator', 'Customer'),
    ('deposit:operator', 'Deposit'),
    ('deposit:operator', 'DepositComplete'),
    ('deposit:operator', 'ProviderCallbackLog'),
    ('deposit:operator', 'ProviderCallbackPayload'),
    ('deposit:operator', 'PaymentTransactionData'),
    ('withdrawal:manager', 'Customer'),
    ('withdrawal:manager', 'Withdrawal'),
    ('withdrawal:manager', 'WithdrawalApprove'),
    ('withdrawal:manager', 'WithdrawalReject'),
    ('withdrawal:manager', 'WithdrawalTransfer'),
    ('withdrawal:manager', 'WithdrawalTransferSucceeded'),
    ('withdrawal:manager', 'WithdrawalTransferFailed'),
    ('withdrawal:manager', 'WithdrawalTransferAcknowledged'),
    ('withdrawal:manager', 'WithdrawalRecipient'),
    ('withdrawal:manager', 'WithdrawalTerminate'),
    ('withdrawal:manager', 'ProviderCallbackLog'),
    ('withdrawal:manager', 'ProviderCallbackPayload'),
    ('withdrawal:manager', 'PaymentTransactionData'),
    ('withdrawal:manager', 'WithdrawalRemark'),
    ('business-setting:manager', 'System'),
    ('business-setting:manager', 'RegSetting'),
    ('business-setting:manager', 'RegSettingUpdate'),
    ('business-setting:manager', 'SettingLog'),
    ('business-setting:manager', 'PaymentSetting'),
    ('business-setting:manager', 'PaymentSettingUpdate'),
    ('business-setting:manager', 'WithdrawalSetting'),
    ('business-setting:manager', 'WithdrawalSettingUpdate'),
    ('business-setting:manager', 'WorkSetting'),
    ('business-setting:manager', 'WorkSettingUpdate'),
    ('business-setting:manager', 'ReferralLevelSetting'),
    ('business-setting:manager', 'ReferralLevelSettingUpdate'),
    ('business-setting:manager', 'CustomerSupportSetting'),
    ('business-setting:manager', 'CustomerSupportSettingUpdate'),
    ('customer-ledger:viewer', 'Finance'),
    ('customer-ledger:viewer', 'Ledger');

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
        'deposit:operator',
        'payment-channel:viewer',
        'withdrawal:manager',
        'business-setting:manager',
        'customer-ledger:viewer',
        'statistics:viewer'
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

UPDATE az_role_menu binding
JOIN az_menu menu ON menu.id = binding.menu_id
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE menu.name = 'Statistics'
  AND binding.del = 0;

UPDATE az_menu
SET del = 1,
    update_time = UTC_TIMESTAMP(6)
WHERE name = 'Statistics'
  AND del = 0;

DELETE FROM sys_i18n
WHERE message_key = 'menu.statistics.title';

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

SET @qi1767643_existing_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'qi1767643' LIMIT 1
);

INSERT INTO az_user (id, del, create_time, update_time)
SELECT @qi1767643_existing_user_id, 0, UTC_TIMESTAMP(6), NULL
WHERE @qi1767643_existing_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user WHERE id = @qi1767643_existing_user_id
  );

INSERT INTO az_user (del, create_time, update_time)
SELECT 0, UTC_TIMESTAMP(6), NULL
WHERE @qi1767643_existing_user_id IS NULL;

SET @qi1767643_user_id := COALESCE(@qi1767643_existing_user_id, LAST_INSERT_ID());

INSERT INTO sys_admin (
    del, create_time, update_time, user_id, username, password, nickname,
    avatar, description, home_path, status
)
SELECT
    0, UTC_TIMESTAMP(6), NULL, @qi1767643_user_id, 'qi1767643',
    '$2y$10$pUUgswjqaEdTn6Cy5hllCecp6d4oYziSEaX0BOYR7Dxoy/9g/YCOm',
    'qi1767643', NULL, '运营管理员', '/dashboard', 1
WHERE @qi1767643_existing_user_id IS NULL;

UPDATE az_user
SET del = 0
WHERE id = @qi1767643_user_id
  AND del <> 0;

UPDATE sys_admin
SET del = 0,
    status = 1
WHERE username = 'qi1767643'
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
    ('admin', 'statistics:viewer'),
    ('qi176531', 'admin'),
    ('qi176531', 'customer:manager'),
    ('qi176531', 'finance:manager'),
    ('qi176531', 'content:manager'),
    ('qi176531', 'market:manager'),
    ('qi176531', 'business-setting:manager'),
    ('qi176531', 'statistics:viewer'),
    ('qi298743', 'admin'),
    ('qi298743', 'customer:manager'),
    ('qi298743', 'deposit:manager'),
    ('qi298743', 'withdrawal:manager'),
    ('qi298743', 'statistics:viewer'),
    ('qi1767643', 'admin'),
    ('qi1767643', 'customer:manager'),
    ('qi1767643', 'content:manager'),
    ('qi1767643', 'market:manager'),
    ('qi1767643', 'business-setting:manager'),
    ('qi1767643', 'deposit:operator'),
    ('qi1767643', 'payment-channel:viewer'),
    ('qi1767643', 'withdrawal:manager'),
    ('qi1767643', 'customer-ledger:viewer'),
    ('qi1767643', 'statistics:viewer');

UPDATE az_user_role binding
JOIN sys_admin admin ON admin.user_id = binding.user_id
JOIN az_role role ON role.id = binding.role_id
LEFT JOIN admin_operation_user_role_seed seed
  ON seed.username = admin.username
 AND seed.role_code = role.code
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE admin.username IN ('qi176531', 'qi298743', 'qi1767643')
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

UPDATE sys_admin
SET home_path = '/dashboard',
    update_time = UTC_TIMESTAMP(6)
WHERE username IN ('admin', 'qi176531', 'qi298743', 'qi1767643')
  AND del = 0
  AND home_path <> '/dashboard';

DROP TEMPORARY TABLE admin_operation_user_role_seed;
DROP TEMPORARY TABLE admin_operation_menu_seed;
DROP TEMPORARY TABLE admin_operation_permission_seed;
DROP TEMPORARY TABLE statistics_permission_seed;
DROP TEMPORARY TABLE admin_operation_role_seed;
