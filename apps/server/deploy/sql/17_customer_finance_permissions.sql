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
    ('GET:/provider-callback/collection/{transactionNo}',
     '/provider-callback/collection/{transactionNo}', 'GET', 1),
    ('GET:/provider-callback/transfer/{transactionNo}',
     '/provider-callback/transfer/{transactionNo}', 'GET', 1),
    ('POST:/provider-callback/collection/{transactionNo}',
     '/provider-callback/collection/{transactionNo}', 'POST', 1),
    ('POST:/provider-callback/transfer/{transactionNo}',
     '/provider-callback/transfer/{transactionNo}', 'POST', 1),
    ('POST:/deposit/catalog', '/deposit/catalog', 'POST', 0),
    ('POST:/deposit/initiate', '/deposit/initiate', 'POST', 0),
    ('POST:/deposit/page', '/deposit/page', 'POST', 0),
    ('POST:/deposit/info/{transactionNo}', '/deposit/info/{transactionNo}', 'POST', 0),
    ('POST:/deposit/continue/{transactionNo}', '/deposit/continue/{transactionNo}', 'POST', 0),
    ('POST:/withdrawal-account/query', '/withdrawal-account/query', 'POST', 0),
    ('POST:/withdrawal-account/bind', '/withdrawal-account/bind', 'POST', 0),
    ('POST:/payment-bank/enabled/page', '/payment-bank/enabled/page', 'POST', 0),
    ('POST:/withdrawal/config', '/withdrawal/config', 'POST', 0),
    ('POST:/withdrawal/submit', '/withdrawal/submit', 'POST', 0),
    ('POST:/withdrawal/page', '/withdrawal/page', 'POST', 0),
    ('POST:/withdrawal/info/{id}', '/withdrawal/info/{id}', 'POST', 0),
    ('POST:/customer-ledger/page', '/customer-ledger/page', 'POST', 0),
    ('POST:/referral-tier/rules', '/referral-tier/rules', 'POST', 0),
    ('POST:/referral-level/rates', '/referral-level/rates', 'POST', 0),
    ('POST:/market/work/config', '/market/work/config', 'POST', 0),
    ('POST:/payment-channel/list', '/payment-channel/list', 'POST', 0),
    ('POST:/payment-channel/info/{id}', '/payment-channel/info/{id}', 'POST', 0),
    ('POST:/payment-channel/create', '/payment-channel/create', 'POST', 0),
    ('POST:/payment-channel/update/{id}', '/payment-channel/update/{id}', 'POST', 0),
    ('POST:/payment-channel/query-mch-balance/{id}', '/payment-channel/query-mch-balance/{id}', 'POST', 0),
    ('POST:/deposit-amount-option/list', '/deposit-amount-option/list', 'POST', 0),
    ('POST:/deposit-amount-option/create', '/deposit-amount-option/create', 'POST', 0),
    ('POST:/deposit-amount-option/update/{optionId}', '/deposit-amount-option/update/{optionId}', 'POST', 0),
    ('POST:/deposit-amount-option/remove/{optionId}', '/deposit-amount-option/remove/{optionId}', 'POST', 0),
    ('POST:/deposit-admin/page', '/deposit-admin/page', 'POST', 0),
    ('POST:/deposit-admin/info/{transactionNo}', '/deposit-admin/info/{transactionNo}', 'POST', 0),
    ('POST:/deposit-admin/complete/{transactionNo}', '/deposit-admin/complete/{transactionNo}', 'POST', 0),
    ('POST:/deposit-admin/query-order/{transactionNo}', '/deposit-admin/query-order/{transactionNo}', 'POST', 0),
    ('POST:/provider-callback-log/page', '/provider-callback-log/page', 'POST', 0),
    ('POST:/provider-callback-log/payload/{id}', '/provider-callback-log/payload/{id}', 'POST', 0),
    ('POST:/payment-bank/list', '/payment-bank/list', 'POST', 0),
    ('POST:/payment-bank/page', '/payment-bank/page', 'POST', 0),
    ('POST:/payment-bank/create', '/payment-bank/create', 'POST', 0),
    ('POST:/payment-bank/update/{id}', '/payment-bank/update/{id}', 'POST', 0),
    ('POST:/payment-bank/import', '/payment-bank/import', 'POST', 0),
    ('POST:/payment-transaction/data/{id}', '/payment-transaction/data/{id}', 'POST', 0),
    ('POST:/payment-transaction/page', '/payment-transaction/page', 'POST', 0),
    ('POST:/withdrawal-amount-option/list', '/withdrawal-amount-option/list', 'POST', 0),
    ('POST:/withdrawal-amount-option/create', '/withdrawal-amount-option/create', 'POST', 0),
    ('POST:/withdrawal-amount-option/update/{optionId}', '/withdrawal-amount-option/update/{optionId}', 'POST', 0),
    ('POST:/withdrawal-amount-option/remove/{optionId}', '/withdrawal-amount-option/remove/{optionId}', 'POST', 0),
    ('POST:/withdrawal-admin/pending-count', '/withdrawal-admin/pending-count', 'POST', 0),
    ('POST:/withdrawal-admin/page', '/withdrawal-admin/page', 'POST', 0),
    ('POST:/withdrawal-admin/info/{id}', '/withdrawal-admin/info/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/approve/{id}', '/withdrawal-admin/approve/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/reject/{id}', '/withdrawal-admin/reject/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/initiate-transfer/{id}', '/withdrawal-admin/initiate-transfer/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/transfer-channels/{id}', '/withdrawal-admin/transfer-channels/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/retry-transfer/{id}', '/withdrawal-admin/retry-transfer/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/query-transfer-order/{transactionNo}', '/withdrawal-admin/query-transfer-order/{transactionNo}', 'POST', 0),
    ('POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}', '/withdrawal-admin/confirm-transfer-acknowledged/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/confirm-transfer-succeeded/{id}', '/withdrawal-admin/confirm-transfer-succeeded/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/confirm-transfer-failed/{id}', '/withdrawal-admin/confirm-transfer-failed/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/terminate-transfer/{id}', '/withdrawal-admin/terminate-transfer/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/recipient/{id}', '/withdrawal-admin/recipient/{id}', 'POST', 0),
    ('POST:/withdrawal-admin/remark/{id}', '/withdrawal-admin/remark/{id}', 'POST', 0),
    ('POST:/customer-ledger-admin/page', '/customer-ledger-admin/page', 'POST', 0),
    ('POST:/setting/payment', '/setting/payment', 'POST', 0),
    ('POST:/setting/payment/update', '/setting/payment/update', 'POST', 0),
    ('POST:/setting/withdrawal', '/setting/withdrawal', 'POST', 0),
    ('POST:/setting/withdrawal/update', '/setting/withdrawal/update', 'POST', 0),
    ('POST:/setting/work', '/setting/work', 'POST', 0),
    ('POST:/setting/work/update', '/setting/work/update', 'POST', 0),
    ('POST:/setting/referral-level', '/setting/referral-level', 'POST', 0),
    ('POST:/setting/referral-level/update', '/setting/referral-level/update', 'POST', 0),
    ('POST:/referral-tier/update', '/referral-tier/update', 'POST', 0),
    ('POST:/customer/balance/add', '/customer/balance/add', 'POST', 0),
    ('POST:/customer/balance/deduct', '/customer/balance/deduct', 'POST', 0),
    ('POST:/customer/daily-earning-rate/update',
     '/customer/daily-earning-rate/update', 'POST', 0),
    ('POST:/customer/withdrawal-account/{customerId}',
     '/customer/withdrawal-account/{customerId}', 'POST', 0),
    ('POST:/customer/withdrawal-account/save',
     '/customer/withdrawal-account/save', 'POST', 0),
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

UPDATE az_permission
SET del = 1, update_time = UTC_TIMESTAMP(6)
WHERE code IN (
    'POST:/withdrawal-account/list',
    'POST:/withdrawal-account/create',
    'POST:/withdrawal-account/update/{id}',
    'POST:/withdrawal-account/remove/{id}',
    'POST:/withdrawal-account/save',
    'GET:/customer/withdrawal-account/{customerId}',
    'POST:/payment-bank/enabled'
);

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
    'POST:/deposit/info/{transactionNo}', 'POST:/deposit/continue/{transactionNo}',
    'POST:/withdrawal-account/query', 'POST:/withdrawal-account/bind',
    'POST:/payment-bank/enabled/page', 'POST:/withdrawal/config',
    'POST:/withdrawal/submit', 'POST:/withdrawal/page', 'POST:/withdrawal/info/{id}',
    'POST:/customer-ledger/page', 'POST:/referral-tier/rules',
    'POST:/referral-level/rates', 'POST:/market/work/config'
);

INSERT INTO finance_permission_binding_seed (role_code, permission_code)
SELECT 'finance:manager', code FROM finance_permission_seed
WHERE code IN (
    'POST:/payment-channel/list', 'POST:/payment-channel/info/{id}',
    'POST:/payment-channel/create', 'POST:/payment-channel/update/{id}',
    'POST:/payment-channel/query-mch-balance/{id}',
    'POST:/deposit-amount-option/list',
    'POST:/deposit-amount-option/create', 'POST:/deposit-amount-option/update/{optionId}',
    'POST:/deposit-amount-option/remove/{optionId}', 'POST:/deposit-admin/page',
    'POST:/deposit-admin/info/{transactionNo}',
    'POST:/deposit-admin/complete/{transactionNo}',
    'POST:/deposit-admin/query-order/{transactionNo}',
    'POST:/provider-callback-log/page', 'POST:/provider-callback-log/payload/{id}',
    'POST:/payment-bank/list', 'POST:/payment-bank/page',
    'POST:/payment-bank/create',
    'POST:/payment-bank/update/{id}', 'POST:/payment-bank/import',
    'POST:/payment-transaction/data/{id}', 'POST:/payment-transaction/page',
    'POST:/withdrawal-amount-option/list', 'POST:/withdrawal-amount-option/create',
    'POST:/withdrawal-amount-option/update/{optionId}',
    'POST:/withdrawal-amount-option/remove/{optionId}',
    'POST:/withdrawal-admin/pending-count', 'POST:/withdrawal-admin/page',
    'POST:/withdrawal-admin/info/{id}', 'POST:/withdrawal-admin/approve/{id}',
    'POST:/withdrawal-admin/reject/{id}',
    'POST:/withdrawal-admin/initiate-transfer/{id}',
    'POST:/withdrawal-admin/transfer-channels/{id}',
    'POST:/withdrawal-admin/retry-transfer/{id}',
    'POST:/withdrawal-admin/query-transfer-order/{transactionNo}',
    'POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}',
    'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}',
    'POST:/withdrawal-admin/confirm-transfer-failed/{id}',
    'POST:/withdrawal-admin/terminate-transfer/{id}',
    'POST:/withdrawal-admin/recipient/{id}',
    'POST:/withdrawal-admin/remark/{id}',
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
    'POST:/customer/daily-earning-rate/update',
    'POST:/customer/withdrawal-account/{customerId}',
    'POST:/customer/withdrawal-account/save',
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
    keep_alive tinyint(1) NOT NULL DEFAULT 0,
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
    ('PaymentChannel', 'Finance', 'menu', NULL, '/finance/payment-channel',
     '/finance/payment-channel/index', 'lucide:credit-card', 10,
     'menu.finance.paymentChannel.title', 'finance:manager'),
    ('DepositAmount', 'Finance', 'menu', NULL, '/finance/deposit-amount',
     '/finance/deposit-amount/index', 'lucide:circle-dollar-sign', 20,
     'menu.finance.depositAmount.title', 'finance:manager'),
    ('Deposit', 'Customer', 'menu', NULL, '/customer/deposit',
     '/finance/deposit/index', 'lucide:arrow-down-to-line', 20,
     'menu.finance.deposit.title', 'finance:manager'),
    ('PaymentBank', 'Finance', 'menu', NULL, '/finance/payment-bank',
     '/finance/payment-bank/index', 'lucide:building-2', 40,
     'menu.finance.paymentBank.title', 'finance:manager'),
    ('WithdrawalAmount', 'Finance', 'menu', NULL, '/finance/withdrawal-amount',
     '/finance/withdrawal-amount/index', 'lucide:badge-dollar-sign', 50,
     'menu.finance.withdrawalAmount.title', 'finance:manager'),
    ('Withdrawal', 'Customer', 'menu', NULL, '/customer/withdrawal',
     '/finance/withdrawal/index', 'lucide:arrow-up-from-line', 30,
     'menu.finance.withdrawal.title', 'finance:manager'),
    ('PaymentTransaction', 'Finance', 'menu', NULL,
     '/finance/payment-transaction', '/finance/payment-transaction/index',
     'lucide:receipt-text', 60,
     'menu.finance.paymentTransaction.title', 'finance:manager'),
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
    ('WorkSetting', 'System', 'menu', NULL, '/system/work-setting',
     '/setting/work/index', 'lucide:calendar-days', 73,
     'menu.system.workSetting.title', 'business-setting:manager'),
    ('ReferralLevelSetting', 'System', 'menu', NULL, '/system/referral-level-setting',
     '/setting/referral-level/index', 'lucide:percent', 74,
     'menu.system.referralLevelSetting.title', 'setting:manager'),
    ('PaymentChannelCreate', 'PaymentChannel', 'button', 'finance:payment-channel:create',
     NULL, NULL, NULL, 1, 'menu.finance.create', 'finance:manager'),
    ('PaymentChannelUpdate', 'PaymentChannel', 'button', 'finance:payment-channel:update',
     NULL, NULL, NULL, 2, 'menu.finance.update', 'finance:manager'),
    ('DepositAmountCreate', 'DepositAmount', 'button', 'finance:deposit-amount:create',
     NULL, NULL, NULL, 1, 'menu.finance.create', 'finance:manager'),
    ('DepositAmountUpdate', 'DepositAmount', 'button', 'finance:deposit-amount:update',
     NULL, NULL, NULL, 2, 'menu.finance.update', 'finance:manager'),
    ('DepositAmountRemove', 'DepositAmount', 'button', 'finance:deposit-amount:remove',
     NULL, NULL, NULL, 3, 'menu.finance.remove', 'finance:manager'),
    ('DepositComplete', 'Deposit', 'button', 'finance:deposit:complete',
     NULL, NULL, NULL, 1, 'menu.finance.deposit.complete', 'finance:manager'),
    ('ProviderCallbackLog', 'Customer', 'button', 'finance:provider-callback:log',
     NULL, NULL, NULL, 2, 'menu.finance.providerCallbackLog', 'finance:manager'),
    ('ProviderCallbackPayload', 'Customer', 'button', 'finance:provider-callback:payload',
     NULL, NULL, NULL, 3, 'menu.finance.providerCallbackPayload', 'finance:manager'),
    ('PaymentBankCreate', 'PaymentBank', 'button', 'finance:payment-bank:create',
     NULL, NULL, NULL, 1, 'menu.finance.create', 'finance:manager'),
    ('PaymentBankUpdate', 'PaymentBank', 'button', 'finance:payment-bank:update',
     NULL, NULL, NULL, 2, 'menu.finance.update', 'finance:manager'),
    ('PaymentBankImport', 'PaymentBank', 'button', 'finance:payment-bank:import',
     NULL, NULL, NULL, 3, 'menu.finance.paymentBank.import', 'finance:manager'),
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
    ('WithdrawalTransfer', 'Withdrawal', 'button', 'finance:withdrawal:transfer',
     NULL, NULL, NULL, 3, 'menu.finance.withdrawal.transfer', 'finance:manager'),
    ('WithdrawalTransferSucceeded', 'Withdrawal', 'button',
     'finance:withdrawal:transfer-succeeded', NULL, NULL, NULL, 4,
     'menu.finance.withdrawal.transferSucceeded', 'finance:manager'),
    ('WithdrawalTransferFailed', 'Withdrawal', 'button',
     'finance:withdrawal:transfer-failed', NULL, NULL, NULL, 5,
     'menu.finance.withdrawal.transferFailed', 'finance:manager'),
    ('WithdrawalTransferAcknowledged', 'Withdrawal', 'button',
     'finance:withdrawal:transfer-acknowledged', NULL, NULL, NULL, 6,
     'menu.finance.withdrawal.transferAcknowledged', 'finance:manager'),
    ('WithdrawalRecipient', 'Withdrawal', 'button',
     'finance:withdrawal:recipient', NULL, NULL, NULL, 7,
     'menu.finance.withdrawal.recipient', 'finance:manager'),
    ('WithdrawalTerminate', 'Withdrawal', 'button',
     'finance:withdrawal:terminate', NULL, NULL, NULL, 8,
     'menu.finance.withdrawal.terminate', 'finance:manager'),
    ('PaymentTransactionData', 'Customer', 'button',
     'finance:payment-transaction:data', NULL, NULL, NULL, 9,
     'menu.finance.paymentTransaction.data', 'finance:manager'),
    ('WithdrawalRemark', 'Withdrawal', 'button', 'finance:withdrawal:remark',
     NULL, NULL, NULL, 10, 'menu.finance.withdrawal.remark', 'finance:manager'),
    ('PaymentSettingUpdate', 'PaymentSetting', 'button', 'setting:payment:update',
     NULL, NULL, NULL, 1, 'menu.system.update', 'setting:manager'),
    ('WithdrawalSettingUpdate', 'WithdrawalSetting', 'button', 'setting:withdrawal:update',
     NULL, NULL, NULL, 1, 'menu.system.update', 'setting:manager'),
    ('WorkSettingUpdate', 'WorkSetting', 'button', 'setting:work:update',
     NULL, NULL, NULL, 1, 'menu.system.update', 'business-setting:manager'),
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
     NULL, NULL, NULL, 7, 'menu.customer.deductBalance', 'customer:manager'),
    ('CustomerDailyEarningRate', 'CustomerList', 'button',
     'customer:daily-earning-rate:update', NULL, NULL, NULL, 8,
     'menu.customer.dailyEarningRate', 'customer:manager'),
    ('CustomerWithdrawalAccount', 'CustomerList', 'button',
     'customer:withdrawal-account:manage', NULL, NULL, NULL, 9,
     'menu.customer.withdrawalAccount', 'customer:manager');

UPDATE finance_menu_seed
SET keep_alive = 1
WHERE name IN (
    'PaymentChannel', 'DepositAmount', 'Deposit', 'PaymentBank',
    'WithdrawalAmount', 'Withdrawal', 'PaymentTransaction', 'Ledger'
);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, 0, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM finance_menu_seed seed
WHERE seed.parent_name = 'ROOT'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM finance_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.parent_name <> 'ROOT' AND seed.type <> 'button'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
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
    menu.keep_alive = seed.keep_alive, menu.built_in = 1,
    menu.update_time = UTC_TIMESTAMP(6)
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
    ('menu.finance.paymentChannel.title', 'en-US', 'Payment Channels'),
    ('menu.finance.paymentChannel.title', 'zh-CN', '支付通道'),
    ('menu.finance.paymentChannel.title', 'ha-NG', 'Hanyoyin biyan kuɗi'),
    ('menu.finance.paymentChannel.title', 'yo-NG', 'Àwọn ọ̀nà ìsanwó'),
    ('menu.finance.depositAmount.title', 'en-US', 'Deposit Amounts'),
    ('menu.finance.depositAmount.title', 'zh-CN', '充值金额'),
    ('menu.finance.depositAmount.title', 'ha-NG', 'Adadin ajiya'),
    ('menu.finance.depositAmount.title', 'yo-NG', 'Iye ìfowósílẹ̀'),
    ('menu.finance.deposit.title', 'en-US', 'Deposits'),
    ('menu.finance.deposit.title', 'zh-CN', '充值记录'),
    ('menu.finance.deposit.title', 'ha-NG', 'Ajiya'),
    ('menu.finance.deposit.title', 'yo-NG', 'Ìfowósílẹ̀'),
    ('menu.finance.paymentBank.title', 'en-US', 'Payment Banks'),
    ('menu.finance.paymentBank.title', 'zh-CN', '支付银行'),
    ('menu.finance.paymentBank.title', 'ha-NG', 'Bankunan biyan kuɗi'),
    ('menu.finance.paymentBank.title', 'yo-NG', 'Àwọn báńkì ìsanwó'),
    ('menu.finance.withdrawalAmount.title', 'en-US', 'Withdrawal Amounts'),
    ('menu.finance.withdrawalAmount.title', 'zh-CN', '提现金额'),
    ('menu.finance.withdrawalAmount.title', 'ha-NG', 'Adadin cire kuɗi'),
    ('menu.finance.withdrawalAmount.title', 'yo-NG', 'Iye yíyọ owó'),
    ('menu.finance.withdrawal.title', 'en-US', 'Withdrawals'),
    ('menu.finance.withdrawal.title', 'zh-CN', '提现记录'),
    ('menu.finance.withdrawal.title', 'ha-NG', 'Cire kuɗi'),
    ('menu.finance.withdrawal.title', 'yo-NG', 'Yíyọ owó'),
    ('menu.finance.paymentTransaction.title', 'en-US', 'Payment Transactions'),
    ('menu.finance.paymentTransaction.title', 'zh-CN', '支付交易'),
    ('menu.finance.paymentTransaction.title', 'ha-NG', 'Mu''amalan biyan kuɗi'),
    ('menu.finance.paymentTransaction.title', 'yo-NG', 'Àwọn ìṣòwò ìsanwó'),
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
    ('menu.finance.providerCallbackLog', 'en-US', 'Provider callback logs'),
    ('menu.finance.providerCallbackLog', 'zh-CN', '提供方回调日志'),
    ('menu.finance.providerCallbackLog', 'ha-NG', 'Rajistan callback na Provider'),
    ('menu.finance.providerCallbackLog', 'yo-NG', 'Àkọsílẹ̀ callback Provider'),
    ('menu.finance.providerCallbackPayload', 'en-US', 'Provider callback payload'),
    ('menu.finance.providerCallbackPayload', 'zh-CN', '提供方回调报文'),
    ('menu.finance.providerCallbackPayload', 'ha-NG', 'Bayanan callback na Provider'),
    ('menu.finance.providerCallbackPayload', 'yo-NG', 'Dátà callback Provider'),
    ('menu.finance.paymentBank.import', 'en-US', 'Import payment banks'),
    ('menu.finance.paymentBank.import', 'zh-CN', '导入支付银行'),
    ('menu.finance.paymentBank.import', 'ha-NG', 'Import payment banks'),
    ('menu.finance.paymentBank.import', 'yo-NG', 'Import payment banks'),
    ('menu.finance.withdrawal.approve', 'en-US', 'Approve withdrawal'),
    ('menu.finance.withdrawal.approve', 'zh-CN', '通过提现'),
    ('menu.finance.withdrawal.approve', 'ha-NG', 'Amince da cire kuɗi'),
    ('menu.finance.withdrawal.approve', 'yo-NG', 'Fọ̀wọ́sí yíyọ owó'),
    ('menu.finance.withdrawal.reject', 'en-US', 'Reject withdrawal'),
    ('menu.finance.withdrawal.reject', 'zh-CN', '拒绝提现'),
    ('menu.finance.withdrawal.reject', 'ha-NG', 'Ƙi cire kuɗi'),
    ('menu.finance.withdrawal.reject', 'yo-NG', 'Kọ̀ yíyọ owó'),
    ('menu.finance.withdrawal.transfer', 'en-US', 'Initiate transfer'),
    ('menu.finance.withdrawal.transfer', 'zh-CN', '发起打款'),
    ('menu.finance.withdrawal.transfer', 'ha-NG', 'Fara transfer'),
    ('menu.finance.withdrawal.transfer', 'yo-NG', 'Bẹ̀rẹ̀ transfer'),
    ('menu.finance.withdrawal.transferSucceeded', 'en-US', 'Confirm transfer succeeded'),
    ('menu.finance.withdrawal.transferSucceeded', 'zh-CN', '确认转账成功'),
    ('menu.finance.withdrawal.transferSucceeded', 'ha-NG', 'Tabbatar transfer ya yi nasara'),
    ('menu.finance.withdrawal.transferSucceeded', 'yo-NG', 'Jẹ́rìí pé transfer ṣàṣeyọrí'),
    ('menu.finance.withdrawal.transferFailed', 'en-US', 'Confirm transfer failed'),
    ('menu.finance.withdrawal.transferFailed', 'zh-CN', '确认转账失败'),
    ('menu.finance.withdrawal.transferFailed', 'ha-NG', 'Tabbatar transfer ya gaza'),
    ('menu.finance.withdrawal.transferFailed', 'yo-NG', 'Jẹ́rìí pé transfer kùnà'),
    ('menu.finance.withdrawal.transferAcknowledged', 'en-US', 'Confirm transfer acknowledged'),
    ('menu.finance.withdrawal.transferAcknowledged', 'zh-CN', '确认转账已受理'),
    ('menu.finance.withdrawal.transferAcknowledged', 'ha-NG', 'Confirm transfer acknowledged'),
    ('menu.finance.withdrawal.transferAcknowledged', 'yo-NG', 'Confirm transfer acknowledged'),
    ('menu.finance.withdrawal.recipient', 'en-US', 'Edit transfer recipient'),
    ('menu.finance.withdrawal.recipient', 'zh-CN', '修改转账收款人'),
    ('menu.finance.withdrawal.recipient', 'ha-NG', 'Edit transfer recipient'),
    ('menu.finance.withdrawal.recipient', 'yo-NG', 'Edit transfer recipient'),
    ('menu.finance.withdrawal.terminate', 'en-US', 'Terminate withdrawal'),
    ('menu.finance.withdrawal.terminate', 'zh-CN', '终止提现'),
    ('menu.finance.withdrawal.terminate', 'ha-NG', 'Terminate withdrawal'),
    ('menu.finance.withdrawal.terminate', 'yo-NG', 'Terminate withdrawal'),
    ('menu.finance.paymentTransaction.data', 'en-US', 'View payment transaction data'),
    ('menu.finance.paymentTransaction.data', 'zh-CN', '查看支付交易报文'),
    ('menu.finance.paymentTransaction.data', 'ha-NG', 'View payment transaction data'),
    ('menu.finance.paymentTransaction.data', 'yo-NG', 'View payment transaction data'),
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
    ('menu.system.workSetting.title', 'en-US', 'Work Setting'),
    ('menu.system.workSetting.title', 'zh-CN', '工作设置'),
    ('menu.system.workSetting.title', 'ha-NG', 'Saitunan aiki'),
    ('menu.system.workSetting.title', 'yo-NG', 'Ètò iṣẹ́'),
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
    ('menu.customer.deductBalance', 'yo-NG', 'Yọ kúrò nínú ìwọ̀ntúnwọ̀nsì Customer'),
    ('menu.customer.dailyEarningRate', 'en-US', 'Edit daily earning rate'),
    ('menu.customer.dailyEarningRate', 'zh-CN', '修改每日收益率'),
    ('menu.customer.dailyEarningRate', 'ha-NG', 'Gyara daily earning rate'),
    ('menu.customer.dailyEarningRate', 'yo-NG', 'Ṣàtúnṣe daily earning rate'),
    ('menu.customer.withdrawalAccount', 'en-US', 'Manage withdrawal account'),
    ('menu.customer.withdrawalAccount', 'zh-CN', '管理提现账户'),
    ('menu.customer.withdrawalAccount', 'ha-NG', 'Sarrafa Withdrawal Account'),
    ('menu.customer.withdrawalAccount', 'yo-NG', 'Ṣàkóso Withdrawal Account');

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
