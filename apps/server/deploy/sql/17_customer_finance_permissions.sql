-- Customer Finance and Referral RBAC resources.
-- Depends on scripts 01 through 16.

SET NAMES utf8mb4;

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, 'finance:manager', '财务管理员',
       '管理充值、提现和客户账本', 1
WHERE NOT EXISTS (SELECT 1 FROM az_role WHERE code = 'finance:manager');

UPDATE az_role
SET del = 0, name = '财务管理员', remark = '管理充值、提现和客户账本',
    built_in = 1, update_time = UTC_TIMESTAMP(6)
WHERE code = 'finance:manager';

DROP TEMPORARY TABLE IF EXISTS finance_permission_seed;
CREATE TEMPORARY TABLE finance_permission_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(255) NOT NULL,
    public_access tinyint(1) NOT NULL DEFAULT 0
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO finance_permission_seed
    (code, target_identifier, target_qualifier, public_access)
VALUES
    ('POST:/payment/callback/{txnId}', '/payment/callback/{txnId}', 'POST', 1),
    ('POST:/deposit/catalog', '/deposit/catalog', 'POST', 0),
    ('POST:/deposit/initiate', '/deposit/initiate', 'POST', 0),
    ('POST:/deposit/page', '/deposit/page', 'POST', 0),
    ('POST:/deposit/info/{txnId}', '/deposit/info/{txnId}', 'POST', 0),
    ('POST:/deposit/continue/{txnId}', '/deposit/continue/{txnId}', 'POST', 0),
    ('POST:/withdrawal-account/list', '/withdrawal-account/list', 'POST', 0),
    ('POST:/withdrawal-account/create', '/withdrawal-account/create', 'POST', 0),
    ('POST:/withdrawal-account/update/{id}', '/withdrawal-account/update/{id}', 'POST', 0),
    ('POST:/withdrawal-account/remove/{id}', '/withdrawal-account/remove/{id}', 'POST', 0),
    ('POST:/withdrawal-bank/enabled', '/withdrawal-bank/enabled', 'POST', 0),
    ('POST:/withdrawal/config', '/withdrawal/config', 'POST', 0),
    ('POST:/withdrawal/submit', '/withdrawal/submit', 'POST', 0),
    ('POST:/withdrawal/page', '/withdrawal/page', 'POST', 0),
    ('POST:/withdrawal/info/{id}', '/withdrawal/info/{id}', 'POST', 0),
    ('POST:/customer-ledger/page', '/customer-ledger/page', 'POST', 0),
    ('POST:/referral-tier/rules', '/referral-tier/rules', 'POST', 0),
    ('POST:/referral-level/rates', '/referral-level/rates', 'POST', 0),
    ('POST:/deposit-channel/list', '/deposit-channel/list', 'POST', 0),
    ('POST:/deposit-channel/info/{channelId}', '/deposit-channel/info/{channelId}', 'POST', 0),
    ('POST:/deposit-channel/create', '/deposit-channel/create', 'POST', 0),
    ('POST:/deposit-channel/update/{channelId}', '/deposit-channel/update/{channelId}', 'POST', 0),
    ('POST:/deposit-channel/remove/{channelId}', '/deposit-channel/remove/{channelId}', 'POST', 0),
    ('POST:/deposit-amount-option/list', '/deposit-amount-option/list', 'POST', 0),
    ('POST:/deposit-amount-option/create', '/deposit-amount-option/create', 'POST', 0),
    ('POST:/deposit-amount-option/update/{optionId}', '/deposit-amount-option/update/{optionId}', 'POST', 0),
    ('POST:/deposit-amount-option/remove/{optionId}', '/deposit-amount-option/remove/{optionId}', 'POST', 0),
    ('POST:/deposit-admin/page', '/deposit-admin/page', 'POST', 0),
    ('POST:/deposit-admin/info/{txnId}', '/deposit-admin/info/{txnId}', 'POST', 0),
    ('POST:/deposit-admin/complete/{txnId}', '/deposit-admin/complete/{txnId}', 'POST', 0),
    ('POST:/payment-callback-log/page', '/payment-callback-log/page', 'POST', 0),
    ('POST:/payment-callback-log/payload/{id}', '/payment-callback-log/payload/{id}', 'POST', 0),
    ('POST:/withdrawal-bank/list', '/withdrawal-bank/list', 'POST', 0),
    ('POST:/withdrawal-bank/create', '/withdrawal-bank/create', 'POST', 0),
    ('POST:/withdrawal-bank/update/{id}', '/withdrawal-bank/update/{id}', 'POST', 0),
    ('POST:/withdrawal-bank/remove/{id}', '/withdrawal-bank/remove/{id}', 'POST', 0),
    ('POST:/withdrawal-amount-option/list', '/withdrawal-amount-option/list', 'POST', 0),
    ('POST:/withdrawal-amount-option/create', '/withdrawal-amount-option/create', 'POST', 0),
    ('POST:/withdrawal-amount-option/update/{optionId}', '/withdrawal-amount-option/update/{optionId}', 'POST', 0),
    ('POST:/withdrawal-amount-option/remove/{optionId}', '/withdrawal-amount-option/remove/{optionId}', 'POST', 0),
    ('POST:/withdrawal-admin/page', '/withdrawal-admin/page', 'POST', 0),
    ('POST:/withdrawal-admin/info/{id}', '/withdrawal-admin/info/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/approve/{id}', '/withdrawal-admin/approve/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/reject/{id}', '/withdrawal-admin/reject/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/paid/{id}', '/withdrawal-admin/paid/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/paid/batch', '/withdrawal-admin/paid/batch', 'POST', 0),
    ('POST:/withdrawal-admin/remark/{id}', '/withdrawal-admin/remark/{id}', 'POST', 0),
    ('POST:/customer-ledger-admin/page', '/customer-ledger-admin/page', 'POST', 0),
    ('POST:/setting/payment', '/setting/payment', 'POST', 0),
    ('POST:/setting/payment/update', '/setting/payment/update', 'POST', 0),
    ('POST:/setting/withdrawal', '/setting/withdrawal', 'POST', 0),
    ('POST:/setting/withdrawal/update', '/setting/withdrawal/update', 'POST', 0),
    ('POST:/setting/referral-level', '/setting/referral-level', 'POST', 0),
    ('POST:/setting/referral-level/update', '/setting/referral-level/update', 'POST', 0),
    ('POST:/referral-tier/update', '/referral-tier/update', 'POST', 0),
    ('POST:/customer/balance/add', '/customer/balance/add', 'POST', 0),
    ('POST:/customer/balance/deduct', '/customer/balance/deduct', 'POST', 0),
    ('POST:/customer-referral-tier/update/{customerId}', '/customer-referral-tier/update/{customerId}', 'POST', 0),
    ('POST:/customer-referral-tier/automatic/{customerId}', '/customer-referral-tier/automatic/{customerId}', 'POST', 0);

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, seed.public_access, 1
FROM finance_permission_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_permission permission WHERE permission.code = seed.code);

UPDATE az_permission permission
JOIN finance_permission_seed seed ON seed.code = permission.code
SET permission.del = 0, permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = seed.target_qualifier,
    permission.public_access = seed.public_access,
    permission.built_in = 1, permission.update_time = UTC_TIMESTAMP(6);

DROP TEMPORARY TABLE IF EXISTS finance_permission_binding_seed;
CREATE TEMPORARY TABLE finance_permission_binding_seed (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO finance_permission_binding_seed (role_code, permission_code)
SELECT 'customer', code FROM finance_permission_seed
WHERE code IN (
    'POST:/deposit/catalog', 'POST:/deposit/initiate', 'POST:/deposit/page',
    'POST:/deposit/info/{txnId}', 'POST:/deposit/continue/{txnId}',
    'POST:/withdrawal-account/list', 'POST:/withdrawal-account/create',
    'POST:/withdrawal-account/update/{id}', 'POST:/withdrawal-account/remove/{id}',
    'POST:/withdrawal-bank/enabled', 'POST:/withdrawal/config',
    'POST:/withdrawal/submit', 'POST:/withdrawal/page', 'POST:/withdrawal/info/{id}',
    'POST:/customer-ledger/page', 'POST:/referral-tier/rules',
    'POST:/referral-level/rates'
);

INSERT INTO finance_permission_binding_seed (role_code, permission_code)
SELECT 'finance:manager', code FROM finance_permission_seed
WHERE code IN (
    'POST:/deposit-channel/list', 'POST:/deposit-channel/info/{channelId}',
    'POST:/deposit-channel/create', 'POST:/deposit-channel/update/{channelId}',
    'POST:/deposit-channel/remove/{channelId}', 'POST:/deposit-amount-option/list',
    'POST:/deposit-amount-option/create', 'POST:/deposit-amount-option/update/{optionId}',
    'POST:/deposit-amount-option/remove/{optionId}', 'POST:/deposit-admin/page',
    'POST:/deposit-admin/info/{txnId}', 'POST:/deposit-admin/complete/{txnId}',
    'POST:/payment-callback-log/page', 'POST:/payment-callback-log/payload/{id}',
    'POST:/withdrawal-bank/list', 'POST:/withdrawal-bank/create',
    'POST:/withdrawal-bank/update/{id}', 'POST:/withdrawal-bank/remove/{id}',
    'POST:/withdrawal-amount-option/list', 'POST:/withdrawal-amount-option/create',
    'POST:/withdrawal-amount-option/update/{optionId}',
    'POST:/withdrawal-amount-option/remove/{optionId}', 'POST:/withdrawal-admin/page',
    'POST:/withdrawal-admin/info/{id}', 'POST:/withdrawal-admin/approve/{id}',
    'POST:/withdrawal-admin/reject/{id}', 'POST:/withdrawal-admin/paid/{id}',
    'POST:/withdrawal-admin/paid/batch', 'POST:/withdrawal-admin/remark/{id}',
    'POST:/customer-ledger-admin/page'
);

INSERT INTO finance_permission_binding_seed (role_code, permission_code)
SELECT 'setting:manager', code FROM finance_permission_seed
WHERE code IN (
    'POST:/setting/payment', 'POST:/setting/payment/update',
    'POST:/setting/withdrawal', 'POST:/setting/withdrawal/update',
    'POST:/setting/referral-level', 'POST:/setting/referral-level/update',
    'POST:/referral-tier/rules', 'POST:/referral-tier/update'
);

INSERT INTO finance_permission_binding_seed (role_code, permission_code)
SELECT 'customer:manager', code FROM finance_permission_seed
WHERE code IN (
    'POST:/customer/balance/add',
    'POST:/customer/balance/deduct',
    'POST:/customer-referral-tier/update/{customerId}',
    'POST:/customer-referral-tier/automatic/{customerId}'
);

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM finance_permission_binding_seed seed
JOIN az_role role ON role.code = seed.role_code AND role.del = 0
JOIN az_permission permission
  ON permission.code = seed.permission_code AND permission.del = 0
WHERE NOT EXISTS (
    SELECT 1 FROM az_role_permission binding
    WHERE binding.role_id = role.id
      AND binding.permission_id = permission.id
      AND binding.del = 0
);

DROP TEMPORARY TABLE IF EXISTS finance_menu_seed;
CREATE TEMPORARY TABLE finance_menu_seed (
    name varchar(255) NOT NULL PRIMARY KEY,
    parent_name varchar(255) NOT NULL,
    type varchar(16) NOT NULL,
    access_code varchar(255) DEFAULT NULL,
    path varchar(500) DEFAULT NULL,
    component varchar(255) DEFAULT NULL,
    icon varchar(255) DEFAULT NULL,
    menu_order int NOT NULL,
    title varchar(255) NOT NULL,
    role_code varchar(255) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO finance_menu_seed
    (name, parent_name, type, access_code, path, component, icon,
     menu_order, title, role_code)
VALUES
    ('Finance', 'ROOT', 'catalog', NULL, '/finance', NULL,
     'lucide:landmark', 20, 'menu.finance.title', 'finance:manager'),
    ('DepositChannel', 'Finance', 'menu', NULL, '/finance/deposit-channel',
     '/finance/deposit-channel/index', 'lucide:credit-card', 10,
     'menu.finance.depositChannel.title', 'finance:manager'),
    ('DepositAmount', 'Finance', 'menu', NULL, '/finance/deposit-amount',
     '/finance/deposit-amount/index', 'lucide:circle-dollar-sign', 20,
     'menu.finance.depositAmount.title', 'finance:manager'),
    ('Deposit', 'Customer', 'menu', NULL, '/customer/deposit',
     '/finance/deposit/index', 'lucide:arrow-down-to-line', 20,
     'menu.finance.deposit.title', 'finance:manager'),
    ('WithdrawalBank', 'Finance', 'menu', NULL, '/finance/withdrawal-bank',
     '/finance/withdrawal-bank/index', 'lucide:building-2', 40,
     'menu.finance.withdrawalBank.title', 'finance:manager'),
    ('WithdrawalAmount', 'Finance', 'menu', NULL, '/finance/withdrawal-amount',
     '/finance/withdrawal-amount/index', 'lucide:badge-dollar-sign', 50,
     'menu.finance.withdrawalAmount.title', 'finance:manager'),
    ('Withdrawal', 'Customer', 'menu', NULL, '/customer/withdrawal',
     '/finance/withdrawal/index', 'lucide:arrow-up-from-line', 30,
     'menu.finance.withdrawal.title', 'finance:manager'),
    ('Ledger', 'Finance', 'menu', NULL, '/finance/ledger',
     '/finance/ledger/index', 'lucide:notebook-tabs', 70,
     'menu.finance.ledger.title', 'finance:manager'),
    ('ReferralTier', 'Finance', 'menu', NULL, '/finance/referral-tier',
     '/finance/referral-tier/index', 'lucide:medal', 80,
     'menu.finance.referralTier.title', 'setting:manager'),
    ('PaymentSetting', 'System', 'menu', NULL, '/system/payment-setting',
     '/setting/payment/index', 'lucide:external-link', 71,
     'menu.system.paymentSetting.title', 'setting:manager'),
    ('WithdrawalSetting', 'System', 'menu', NULL, '/system/withdrawal-setting',
     '/setting/withdrawal/index', 'lucide:settings-2', 72,
     'menu.system.withdrawalSetting.title', 'setting:manager'),
    ('ReferralLevelSetting', 'System', 'menu', NULL, '/system/referral-level-setting',
     '/setting/referral-level/index', 'lucide:percent', 73,
     'menu.system.referralLevelSetting.title', 'setting:manager'),
    ('DepositChannelCreate', 'DepositChannel', 'button', 'finance:deposit-channel:create',
     NULL, NULL, NULL, 1, 'menu.finance.create', 'finance:manager'),
    ('DepositChannelUpdate', 'DepositChannel', 'button', 'finance:deposit-channel:update',
     NULL, NULL, NULL, 2, 'menu.finance.update', 'finance:manager'),
    ('DepositChannelRemove', 'DepositChannel', 'button', 'finance:deposit-channel:remove',
     NULL, NULL, NULL, 3, 'menu.finance.remove', 'finance:manager'),
    ('DepositAmountCreate', 'DepositAmount', 'button', 'finance:deposit-amount:create',
     NULL, NULL, NULL, 1, 'menu.finance.create', 'finance:manager'),
    ('DepositAmountUpdate', 'DepositAmount', 'button', 'finance:deposit-amount:update',
     NULL, NULL, NULL, 2, 'menu.finance.update', 'finance:manager'),
    ('DepositAmountRemove', 'DepositAmount', 'button', 'finance:deposit-amount:remove',
     NULL, NULL, NULL, 3, 'menu.finance.remove', 'finance:manager'),
    ('DepositComplete', 'Deposit', 'button', 'finance:deposit:complete',
     NULL, NULL, NULL, 1, 'menu.finance.deposit.complete', 'finance:manager'),
    ('DepositCallbackLog', 'Deposit', 'button', 'finance:deposit:callback-log',
     NULL, NULL, NULL, 2, 'menu.finance.deposit.callbackLog', 'finance:manager'),
    ('DepositCallbackPayload', 'Deposit', 'button', 'finance:deposit:callback-payload',
     NULL, NULL, NULL, 3, 'menu.finance.deposit.callbackPayload', 'finance:manager'),
    ('WithdrawalBankCreate', 'WithdrawalBank', 'button', 'finance:withdrawal-bank:create',
     NULL, NULL, NULL, 1, 'menu.finance.create', 'finance:manager'),
    ('WithdrawalBankUpdate', 'WithdrawalBank', 'button', 'finance:withdrawal-bank:update',
     NULL, NULL, NULL, 2, 'menu.finance.update', 'finance:manager'),
    ('WithdrawalBankRemove', 'WithdrawalBank', 'button', 'finance:withdrawal-bank:remove',
     NULL, NULL, NULL, 3, 'menu.finance.remove', 'finance:manager'),
    ('WithdrawalAmountCreate', 'WithdrawalAmount', 'button', 'finance:withdrawal-amount:create',
     NULL, NULL, NULL, 1, 'menu.finance.create', 'finance:manager'),
    ('WithdrawalAmountUpdate', 'WithdrawalAmount', 'button', 'finance:withdrawal-amount:update',
     NULL, NULL, NULL, 2, 'menu.finance.update', 'finance:manager'),
    ('WithdrawalAmountRemove', 'WithdrawalAmount', 'button', 'finance:withdrawal-amount:remove',
     NULL, NULL, NULL, 3, 'menu.finance.remove', 'finance:manager'),
    ('WithdrawalApprove', 'Withdrawal', 'button', 'finance:withdrawal:approve',
     NULL, NULL, NULL, 1, 'menu.finance.withdrawal.approve', 'finance:manager'),
    ('WithdrawalReject', 'Withdrawal', 'button', 'finance:withdrawal:reject',
     NULL, NULL, NULL, 2, 'menu.finance.withdrawal.reject', 'finance:manager'),
    ('WithdrawalPaid', 'Withdrawal', 'button', 'finance:withdrawal:paid',
     NULL, NULL, NULL, 3, 'menu.finance.withdrawal.paid', 'finance:manager'),
    ('WithdrawalBatchPaid', 'Withdrawal', 'button', 'finance:withdrawal:batch-paid',
     NULL, NULL, NULL, 4, 'menu.finance.withdrawal.batchPaid', 'finance:manager'),
    ('WithdrawalRemark', 'Withdrawal', 'button', 'finance:withdrawal:remark',
     NULL, NULL, NULL, 5, 'menu.finance.withdrawal.remark', 'finance:manager'),
    ('PaymentSettingUpdate', 'PaymentSetting', 'button', 'setting:payment:update',
     NULL, NULL, NULL, 1, 'menu.system.update', 'setting:manager'),
    ('WithdrawalSettingUpdate', 'WithdrawalSetting', 'button', 'setting:withdrawal:update',
     NULL, NULL, NULL, 1, 'menu.system.update', 'setting:manager'),
    ('ReferralLevelSettingUpdate', 'ReferralLevelSetting', 'button',
     'setting:referral-level:update', NULL, NULL, NULL, 1,
     'menu.system.update', 'setting:manager'),
    ('ReferralTierUpdate', 'ReferralTier', 'button', 'setting:referral-tier:update',
     NULL, NULL, NULL, 1, 'menu.finance.update', 'setting:manager'),
    ('CustomerReferralTierUpdate', 'CustomerList', 'button', 'customer:referral-tier:update',
     NULL, NULL, NULL, 4, 'menu.customer.updateReferralTier', 'customer:manager'),
    ('CustomerReferralTierAutomatic', 'CustomerList', 'button',
     'customer:referral-tier:automatic', NULL, NULL, NULL, 5,
     'menu.customer.enableAutomaticTier', 'customer:manager'),
    ('CustomerBalanceAdd', 'CustomerList', 'button', 'customer:balance:add',
     NULL, NULL, NULL, 6, 'menu.customer.addBalance', 'customer:manager'),
    ('CustomerBalanceDeduct', 'CustomerList', 'button', 'customer:balance:deduct',
     NULL, NULL, NULL, 7, 'menu.customer.deductBalance', 'customer:manager');

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, 0, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.icon,
       seed.menu_order, seed.title, 1
FROM finance_menu_seed seed
WHERE seed.parent_name = 'ROOT'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.icon,
       seed.menu_order, seed.title, 1
FROM finance_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.parent_name <> 'ROOT' AND seed.type <> 'button'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.icon,
       seed.menu_order, seed.title, 1
FROM finance_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.type = 'button'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

UPDATE az_menu menu
JOIN finance_menu_seed seed ON seed.name = menu.name
LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
SET menu.del = 0,
    menu.pid = CASE WHEN seed.parent_name = 'ROOT' THEN 0 ELSE parent.id END,
    menu.type = seed.type, menu.status = 1, menu.access_code = seed.access_code,
    menu.path = seed.path, menu.component = seed.component, menu.icon = seed.icon,
    menu.`order` = seed.menu_order, menu.title = seed.title,
    menu.built_in = 1, menu.update_time = UTC_TIMESTAMP(6)
WHERE seed.parent_name = 'ROOT' OR parent.id IS NOT NULL;

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM finance_menu_seed seed
JOIN az_role role ON role.code = seed.role_code AND role.del = 0
JOIN az_menu menu ON menu.name = seed.name AND menu.del = 0
WHERE NOT EXISTS (
    SELECT 1 FROM az_role_menu binding
    WHERE binding.role_id = role.id AND binding.menu_id = menu.id AND binding.del = 0
);

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM az_role role JOIN az_menu menu ON menu.name = 'System' AND menu.del = 0
WHERE role.code = 'setting:manager' AND role.del = 0
  AND NOT EXISTS (
    SELECT 1 FROM az_role_menu binding
    WHERE binding.role_id = role.id AND binding.menu_id = menu.id AND binding.del = 0
  );

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM az_role role
JOIN az_menu menu ON menu.del = 0
WHERE (
       (role.code = 'finance:manager' AND menu.name = 'Customer')
       OR (role.code = 'setting:manager' AND menu.name = 'Finance')
  )
  AND role.del = 0
  AND NOT EXISTS (
    SELECT 1 FROM az_role_menu binding
    WHERE binding.role_id = role.id AND binding.menu_id = menu.id AND binding.del = 0
  );

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
FROM sys_admin admin
JOIN az_role role ON role.code = 'finance:manager' AND role.del = 0
WHERE admin.username = 'admin' AND admin.del = 0
  AND NOT EXISTS (
    SELECT 1 FROM az_user_role binding
    WHERE binding.user_id = admin.user_id AND binding.role_id = role.id AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS finance_i18n_seed;
CREATE TEMPORARY TABLE finance_i18n_seed (
    message_key varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    locale varchar(20) NOT NULL,
    i18n_value text NOT NULL,
    PRIMARY KEY (message_key, locale)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO finance_i18n_seed (message_key, locale, i18n_value)
VALUES
    ('menu.finance.title', 'en-US', 'Finance'),
    ('menu.finance.title', 'zh-CN', '财务管理'),
    ('menu.finance.title', 'ha-NG', 'Kula da kuɗi'),
    ('menu.finance.title', 'yo-NG', 'Ìkóso owó'),
    ('menu.finance.depositChannel.title', 'en-US', 'Deposit Channels'),
    ('menu.finance.depositChannel.title', 'zh-CN', '充值通道'),
    ('menu.finance.depositChannel.title', 'ha-NG', 'Hanyoyin ajiya'),
    ('menu.finance.depositChannel.title', 'yo-NG', 'Àwọn ọ̀nà ìfowósílẹ̀'),
    ('menu.finance.depositAmount.title', 'en-US', 'Deposit Amounts'),
    ('menu.finance.depositAmount.title', 'zh-CN', '充值金额'),
    ('menu.finance.depositAmount.title', 'ha-NG', 'Adadin ajiya'),
    ('menu.finance.depositAmount.title', 'yo-NG', 'Iye ìfowósílẹ̀'),
    ('menu.finance.deposit.title', 'en-US', 'Deposits'),
    ('menu.finance.deposit.title', 'zh-CN', '充值记录'),
    ('menu.finance.deposit.title', 'ha-NG', 'Ajiya'),
    ('menu.finance.deposit.title', 'yo-NG', 'Ìfowósílẹ̀'),
    ('menu.finance.withdrawalBank.title', 'en-US', 'Withdrawal Banks'),
    ('menu.finance.withdrawalBank.title', 'zh-CN', '提现银行'),
    ('menu.finance.withdrawalBank.title', 'ha-NG', 'Bankunan cire kuɗi'),
    ('menu.finance.withdrawalBank.title', 'yo-NG', 'Àwọn báńkì yíyọ owó'),
    ('menu.finance.withdrawalAmount.title', 'en-US', 'Withdrawal Amounts'),
    ('menu.finance.withdrawalAmount.title', 'zh-CN', '提现金额'),
    ('menu.finance.withdrawalAmount.title', 'ha-NG', 'Adadin cire kuɗi'),
    ('menu.finance.withdrawalAmount.title', 'yo-NG', 'Iye yíyọ owó'),
    ('menu.finance.withdrawal.title', 'en-US', 'Withdrawals'),
    ('menu.finance.withdrawal.title', 'zh-CN', '提现记录'),
    ('menu.finance.withdrawal.title', 'ha-NG', 'Cire kuɗi'),
    ('menu.finance.withdrawal.title', 'yo-NG', 'Yíyọ owó'),
    ('menu.finance.ledger.title', 'en-US', 'Balance Ledger'),
    ('menu.finance.ledger.title', 'zh-CN', '余额账本'),
    ('menu.finance.ledger.title', 'ha-NG', 'Littafin ma''auni'),
    ('menu.finance.ledger.title', 'yo-NG', 'Ìwé ìwọ̀ntúnwọ̀nsì'),
    ('menu.finance.referralTier.title', 'en-US', 'Referral Tiers'),
    ('menu.finance.referralTier.title', 'zh-CN', '推荐等级'),
    ('menu.finance.referralTier.title', 'ha-NG', 'Matakan referral'),
    ('menu.finance.referralTier.title', 'yo-NG', 'Àwọn ìpele referral'),
    ('menu.finance.create', 'en-US', 'Create'),
    ('menu.finance.create', 'zh-CN', '新增'),
    ('menu.finance.create', 'ha-NG', 'Ƙirƙira'),
    ('menu.finance.create', 'yo-NG', 'Ṣẹ̀dá'),
    ('menu.finance.update', 'en-US', 'Update'),
    ('menu.finance.update', 'zh-CN', '修改'),
    ('menu.finance.update', 'ha-NG', 'Sabunta'),
    ('menu.finance.update', 'yo-NG', 'Ṣàtúnṣe'),
    ('menu.finance.remove', 'en-US', 'Remove'),
    ('menu.finance.remove', 'zh-CN', '删除'),
    ('menu.finance.remove', 'ha-NG', 'Share'),
    ('menu.finance.remove', 'yo-NG', 'Paarẹ́'),
    ('menu.finance.deposit.complete', 'en-US', 'Complete deposit'),
    ('menu.finance.deposit.complete', 'zh-CN', '确认充值完成'),
    ('menu.finance.deposit.complete', 'ha-NG', 'Kammala ajiya'),
    ('menu.finance.deposit.complete', 'yo-NG', 'Parí ìfowósílẹ̀'),
    ('menu.finance.deposit.callbackLog', 'en-US', 'Callback logs'),
    ('menu.finance.deposit.callbackLog', 'zh-CN', '回调日志'),
    ('menu.finance.deposit.callbackLog', 'ha-NG', 'Rajistan callback'),
    ('menu.finance.deposit.callbackLog', 'yo-NG', 'Àkọsílẹ̀ callback'),
    ('menu.finance.deposit.callbackPayload', 'en-US', 'Callback payload'),
    ('menu.finance.deposit.callbackPayload', 'zh-CN', '回调报文'),
    ('menu.finance.deposit.callbackPayload', 'ha-NG', 'Bayanan callback'),
    ('menu.finance.deposit.callbackPayload', 'yo-NG', 'Dátà callback'),
    ('menu.finance.withdrawal.approve', 'en-US', 'Approve withdrawal'),
    ('menu.finance.withdrawal.approve', 'zh-CN', '通过提现'),
    ('menu.finance.withdrawal.approve', 'ha-NG', 'Amince da cire kuɗi'),
    ('menu.finance.withdrawal.approve', 'yo-NG', 'Fọ̀wọ́sí yíyọ owó'),
    ('menu.finance.withdrawal.reject', 'en-US', 'Reject withdrawal'),
    ('menu.finance.withdrawal.reject', 'zh-CN', '拒绝提现'),
    ('menu.finance.withdrawal.reject', 'ha-NG', 'Ƙi cire kuɗi'),
    ('menu.finance.withdrawal.reject', 'yo-NG', 'Kọ̀ yíyọ owó'),
    ('menu.finance.withdrawal.paid', 'en-US', 'Mark paid'),
    ('menu.finance.withdrawal.paid', 'zh-CN', '标记已支付'),
    ('menu.finance.withdrawal.paid', 'ha-NG', 'Sa alamar an biya'),
    ('menu.finance.withdrawal.paid', 'yo-NG', 'Samisi pé a ti san'),
    ('menu.finance.withdrawal.batchPaid', 'en-US', 'Batch mark paid'),
    ('menu.finance.withdrawal.batchPaid', 'zh-CN', '批量标记已支付'),
    ('menu.finance.withdrawal.batchPaid', 'ha-NG', 'Sa alamar an biya a rukuni'),
    ('menu.finance.withdrawal.batchPaid', 'yo-NG', 'Samisi ìsanwó lápọ̀'),
    ('menu.finance.withdrawal.remark', 'en-US', 'Edit remark'),
    ('menu.finance.withdrawal.remark', 'zh-CN', '修改备注'),
    ('menu.finance.withdrawal.remark', 'ha-NG', 'Gyara bayani'),
    ('menu.finance.withdrawal.remark', 'yo-NG', 'Ṣàtúnṣe àkíyèsí'),
    ('menu.system.paymentSetting.title', 'en-US', 'Payment Setting'),
    ('menu.system.paymentSetting.title', 'zh-CN', '支付设置'),
    ('menu.system.paymentSetting.title', 'ha-NG', 'Saitunan biyan kuɗi'),
    ('menu.system.paymentSetting.title', 'yo-NG', 'Ètò ìsanwó'),
    ('menu.system.withdrawalSetting.title', 'en-US', 'Withdrawal Setting'),
    ('menu.system.withdrawalSetting.title', 'zh-CN', '提现设置'),
    ('menu.system.withdrawalSetting.title', 'ha-NG', 'Saitunan cire kuɗi'),
    ('menu.system.withdrawalSetting.title', 'yo-NG', 'Ètò yíyọ owó'),
    ('menu.system.referralLevelSetting.title', 'en-US', 'Referral Level Setting'),
    ('menu.system.referralLevelSetting.title', 'zh-CN', '推荐层级设置'),
    ('menu.system.referralLevelSetting.title', 'ha-NG', 'Saitunan referral level'),
    ('menu.system.referralLevelSetting.title', 'yo-NG', 'Ètò referral level'),
    ('menu.system.update', 'en-US', 'Update setting'),
    ('menu.system.update', 'zh-CN', '修改设置'),
    ('menu.system.update', 'ha-NG', 'Sabunta saituna'),
    ('menu.system.update', 'yo-NG', 'Ṣàtúnṣe ètò'),
    ('menu.customer.updateReferralTier', 'en-US', 'Change referral tier'),
    ('menu.customer.updateReferralTier', 'zh-CN', '修改推荐等级'),
    ('menu.customer.updateReferralTier', 'ha-NG', 'Canja matakin referral'),
    ('menu.customer.updateReferralTier', 'yo-NG', 'Yí ìpele referral padà'),
    ('menu.customer.enableAutomaticTier', 'en-US', 'Enable automatic tier'),
    ('menu.customer.enableAutomaticTier', 'zh-CN', '启用自动等级'),
    ('menu.customer.enableAutomaticTier', 'ha-NG', 'Kunna mataki na atomatik'),
    ('menu.customer.enableAutomaticTier', 'yo-NG', 'Mú ìpele aládàáṣe ṣiṣẹ́'),
    ('menu.customer.addBalance', 'en-US', 'Add Customer balance'),
    ('menu.customer.addBalance', 'zh-CN', '添加客户余额'),
    ('menu.customer.addBalance', 'ha-NG', 'Ƙara ma''aunin Customer'),
    ('menu.customer.addBalance', 'yo-NG', 'Fi kún ìwọ̀ntúnwọ̀nsì Customer'),
    ('menu.customer.deductBalance', 'en-US', 'Deduct Customer balance'),
    ('menu.customer.deductBalance', 'zh-CN', '扣减客户余额'),
    ('menu.customer.deductBalance', 'ha-NG', 'Rage ma''aunin Customer'),
    ('menu.customer.deductBalance', 'yo-NG', 'Yọ kúrò nínú ìwọ̀ntúnwọ̀nsì Customer');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', seed.message_key, seed.locale, seed.i18n_value, UTC_TIMESTAMP(6)
FROM finance_i18n_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n current_message
    WHERE current_message.message_key = seed.message_key
      AND current_message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

DROP TEMPORARY TABLE IF EXISTS finance_i18n_seed;
DROP TEMPORARY TABLE IF EXISTS finance_menu_seed;
DROP TEMPORARY TABLE IF EXISTS finance_permission_binding_seed;
DROP TEMPORARY TABLE IF EXISTS finance_permission_seed;
