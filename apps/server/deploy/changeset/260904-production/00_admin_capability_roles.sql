-- One-time Admin module Role migration.
-- Baseline: production-equivalent qint_0903_1 snapshot verified on 2026-09-04.
-- The database fingerprint is authoritative; no Git commit identifies this baseline.
-- Captured on MySQL 8.0.37: 18 active Roles, 17 built-in, 11 retired codes,
-- 23 new target codes absent, and 8 inactive-target relationship remnants.
-- Execute exactly once in one MySQL session while application writes are stopped.
-- Target assignments are projected from each RBAC Subject's complete Effective Access.
-- The migration never reads usernames and permits only POST:/payment-bank/list as new access.
-- The executor needs CREATE ROUTINE privileges; the rollback wrapper is removed before the final gate.

SET NAMES utf8mb4;
SET SESSION group_concat_max_len = 1000000;

SELECT 'MIGRATION_ENVIRONMENT' AS report_type,
       DATABASE() AS database_name,
       VERSION() AS mysql_version;

DROP TEMPORARY TABLE IF EXISTS admin_capability_role_seed;
CREATE TEMPORARY TABLE admin_capability_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    name varchar(255) NOT NULL,
    remark varchar(500) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_role_seed (code, name, remark)
VALUES
    ('admin', 'Admin 基础访问', 'Admin User 基础访问'),
    ('content:about-us:manage', 'About Us 管理', 'About Us 管理能力'),
    ('content:announcement:manage', 'Announcement 管理', 'Announcement 管理能力'),
    ('content:banner:manage', 'Banner 管理', 'Banner 管理能力'),
    ('content:news:manage', 'News 管理', 'News 管理能力'),
    ('customer-ledger:viewer', '客户账本查看', '查看客户余额账本'),
    ('customer:account:manage', '客户账户管理', '客户账户管理能力'),
    ('customer:balance-and-earning:manage', '客户余额与收益管理', '客户余额与收益管理能力'),
    ('customer:referral:manage', '客户推荐管理', '客户推荐管理能力'),
    ('customer:withdrawal-account:manage', '客户提现账户管理', '客户提现账户管理能力'),
    ('customer', '客户基础访问', 'Customer 基础访问'),
    ('finance:deposit-amount:manage', '充值金额管理', '充值金额管理能力'),
    ('finance:deposit:process', '客户充值处理', '客户充值处理能力'),
    ('finance:deposit:view', '客户充值查看', '客户充值查看能力'),
    ('finance:payment-bank:manage', '支付银行管理', '支付银行管理能力'),
    ('finance:payment-channel:manage', '支付通道管理', '支付通道管理能力'),
    ('finance:payment-transaction-diagnostics:view', '支付交易诊断查看', '支付交易诊断查看能力'),
    ('finance:withdrawal-amount:manage', '提现金额管理', '提现金额管理能力'),
    ('finance:withdrawal:execute', '客户提现执行', '客户提现执行能力'),
    ('finance:withdrawal:review', '客户提现审核', '客户提现审核能力'),
    ('i18n:manager', '国际化配置管理', '维护动态国际化配置'),
    ('image:manager', '托管图片管理', '查看和删除托管图片'),
    ('market:category:manage', 'Product Category 管理', 'Product Category 管理能力'),
    ('market:product:manage', 'Product 管理', 'Product 管理能力'),
    ('rbac:manager', 'RBAC 管理', '维护后台用户、角色、权限和菜单'),
    ('setting:customer-operations:manage', '客户运营设置管理', '客户运营设置管理能力'),
    ('setting:log:view', '设置日志查看', '设置日志查看能力'),
    ('setting:payment-withdrawal:manage', '资金规则设置管理', '资金规则设置管理能力'),
    ('setting:referral-rules:manage', '推荐规则设置管理', '推荐规则设置管理能力'),
    ('statistics:viewer', '运营统计查看', '查看运营统计数据');

DROP TEMPORARY TABLE IF EXISTS admin_capability_role_permission_seed;
CREATE TEMPORARY TABLE admin_capability_role_permission_seed (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_role_permission_seed (role_code, permission_code)
VALUES
    ('admin', 'GET:/sys/admin/menu/access-codes'),
    ('admin', 'GET:/sys/admin/menu/routes'),
    ('admin', 'GET:/sys/admin/role-codes'),
    ('admin', 'GET:/sys/admin/user-info'),
    ('admin', 'POST:/image/finalize'),
    ('admin', 'POST:/image/presign'),
    ('admin', 'POST:/sys/admin/password/update'),
    ('admin', 'POST:/sys/admin/user-info/update'),
    ('admin', 'POST:/sys/i18n-message/bundle/{category}'),
    ('content:about-us:manage', 'POST:/about-us/info'),
    ('content:about-us:manage', 'POST:/about-us/update'),
    ('content:announcement:manage', 'POST:/announcement/create'),
    ('content:announcement:manage', 'POST:/announcement/disable/{id}'),
    ('content:announcement:manage', 'POST:/announcement/enable/{id}'),
    ('content:announcement:manage', 'POST:/announcement/info/{id}'),
    ('content:announcement:manage', 'POST:/announcement/page'),
    ('content:announcement:manage', 'POST:/announcement/recipient/search'),
    ('content:announcement:manage', 'POST:/announcement/remove/{id}'),
    ('content:announcement:manage', 'POST:/announcement/update/{id}'),
    ('content:banner:manage', 'POST:/banner/create'),
    ('content:banner:manage', 'POST:/banner/disable/{id}'),
    ('content:banner:manage', 'POST:/banner/enable/{id}'),
    ('content:banner:manage', 'POST:/banner/page'),
    ('content:banner:manage', 'POST:/banner/remove/{id}'),
    ('content:banner:manage', 'POST:/banner/update/{id}'),
    ('content:news:manage', 'POST:/news/create'),
    ('content:news:manage', 'POST:/news/disable/{id}'),
    ('content:news:manage', 'POST:/news/enable/{id}'),
    ('content:news:manage', 'POST:/news/page'),
    ('content:news:manage', 'POST:/news/remove/{id}'),
    ('content:news:manage', 'POST:/news/update/{id}'),
    ('content:news:manage', 'POST:/news/view-count/{id}'),
    ('customer-ledger:viewer', 'POST:/customer-ledger-admin/page'),
    ('customer:account:manage', 'GET:/customer/info/{id}'),
    ('customer:account:manage', 'POST:/customer/page'),
    ('customer:account:manage', 'POST:/customer/password/replace'),
    ('customer:account:manage', 'POST:/customer/payment-password/reset'),
    ('customer:account:manage', 'POST:/customer/real-customer/update'),
    ('customer:account:manage', 'POST:/customer/status/update'),
    ('customer:account:manage', 'POST:/customer/team/page'),
    ('customer:balance-and-earning:manage', 'GET:/customer/info/{id}'),
    ('customer:balance-and-earning:manage', 'POST:/customer/balance/add'),
    ('customer:balance-and-earning:manage', 'POST:/customer/balance/deduct'),
    ('customer:balance-and-earning:manage', 'POST:/customer/daily-earning-rate/update'),
    ('customer:balance-and-earning:manage', 'POST:/customer/page'),
    ('customer:balance-and-earning:manage', 'POST:/customer/team/page'),
    ('customer:referral:manage', 'GET:/customer/info/{id}'),
    ('customer:referral:manage', 'POST:/customer-referral-tier/automatic/{customerId}'),
    ('customer:referral:manage', 'POST:/customer-referral-tier/update/{customerId}'),
    ('customer:referral:manage', 'POST:/customer/page'),
    ('customer:referral:manage', 'POST:/customer/team/page'),
    ('customer:withdrawal-account:manage', 'GET:/customer/info/{id}'),
    ('customer:withdrawal-account:manage', 'POST:/customer/page'),
    ('customer:withdrawal-account:manage', 'POST:/customer/team/page'),
    ('customer:withdrawal-account:manage', 'POST:/customer/withdrawal-account/save'),
    ('customer:withdrawal-account:manage', 'POST:/customer/withdrawal-account/{customerId}'),
    ('customer:withdrawal-account:manage', 'POST:/payment-bank/list'),
    ('customer', 'GET:/customer/user-info'),
    ('customer', 'POST:/customer-ledger/page'),
    ('customer', 'POST:/customer/password/update'),
    ('customer', 'POST:/customer/payment-password/update'),
    ('customer', 'POST:/customer/profile/update'),
    ('customer', 'POST:/deposit/catalog'),
    ('customer', 'POST:/deposit/continue/{transactionNo}'),
    ('customer', 'POST:/deposit/info/{transactionNo}'),
    ('customer', 'POST:/deposit/initiate'),
    ('customer', 'POST:/deposit/page'),
    ('customer', 'POST:/image/finalize'),
    ('customer', 'POST:/image/presign'),
    ('customer', 'POST:/market/ledger/page'),
    ('customer', 'POST:/market/order/complete-work'),
    ('customer', 'POST:/market/order/page'),
    ('customer', 'POST:/market/order/purchase'),
    ('customer', 'POST:/market/order/transfer-out'),
    ('customer', 'POST:/market/product/summary'),
    ('customer', 'POST:/market/work/config'),
    ('customer', 'POST:/payment-bank/enabled/page'),
    ('customer', 'POST:/referral-level/rates'),
    ('customer', 'POST:/referral-tier/rules'),
    ('customer', 'POST:/team-customer/overview'),
    ('customer', 'POST:/team-customer/page'),
    ('customer', 'POST:/withdrawal-account/bind'),
    ('customer', 'POST:/withdrawal-account/query'),
    ('customer', 'POST:/withdrawal/config'),
    ('customer', 'POST:/withdrawal/info/{id}'),
    ('customer', 'POST:/withdrawal/page'),
    ('customer', 'POST:/withdrawal/submit'),
    ('finance:deposit-amount:manage', 'POST:/deposit-amount-option/create'),
    ('finance:deposit-amount:manage', 'POST:/deposit-amount-option/list'),
    ('finance:deposit-amount:manage', 'POST:/deposit-amount-option/remove/{optionId}'),
    ('finance:deposit-amount:manage', 'POST:/deposit-amount-option/update/{optionId}'),
    ('finance:deposit:process', 'POST:/deposit-admin/complete/{transactionNo}'),
    ('finance:deposit:process', 'POST:/deposit-admin/info/{transactionNo}'),
    ('finance:deposit:process', 'POST:/deposit-admin/page'),
    ('finance:deposit:process', 'POST:/deposit-admin/query-order/{transactionNo}'),
    ('finance:deposit:process', 'POST:/payment-channel/list'),
    ('finance:deposit:process', 'POST:/payment-transaction/data/{id}'),
    ('finance:deposit:process', 'POST:/provider-callback-log/page'),
    ('finance:deposit:process', 'POST:/provider-callback-log/payload/{id}'),
    ('finance:deposit:view', 'POST:/deposit-admin/info/{transactionNo}'),
    ('finance:deposit:view', 'POST:/deposit-admin/page'),
    ('finance:deposit:view', 'POST:/payment-channel/list'),
    ('finance:payment-bank:manage', 'POST:/payment-bank/create'),
    ('finance:payment-bank:manage', 'POST:/payment-bank/import'),
    ('finance:payment-bank:manage', 'POST:/payment-bank/list'),
    ('finance:payment-bank:manage', 'POST:/payment-bank/page'),
    ('finance:payment-bank:manage', 'POST:/payment-bank/update/{id}'),
    ('finance:payment-channel:manage', 'POST:/payment-channel/create'),
    ('finance:payment-channel:manage', 'POST:/payment-channel/info/{id}'),
    ('finance:payment-channel:manage', 'POST:/payment-channel/list'),
    ('finance:payment-channel:manage', 'POST:/payment-channel/query-mch-balance/{id}'),
    ('finance:payment-channel:manage', 'POST:/payment-channel/update/{id}'),
    ('finance:payment-transaction-diagnostics:view', 'POST:/payment-transaction/data/{id}'),
    ('finance:payment-transaction-diagnostics:view', 'POST:/payment-transaction/page'),
    ('finance:payment-transaction-diagnostics:view', 'POST:/provider-callback-log/page'),
    ('finance:payment-transaction-diagnostics:view', 'POST:/provider-callback-log/payload/{id}'),
    ('finance:withdrawal-amount:manage', 'POST:/withdrawal-amount-option/create'),
    ('finance:withdrawal-amount:manage', 'POST:/withdrawal-amount-option/list'),
    ('finance:withdrawal-amount:manage', 'POST:/withdrawal-amount-option/remove/{optionId}'),
    ('finance:withdrawal-amount:manage', 'POST:/withdrawal-amount-option/update/{optionId}'),
    ('finance:withdrawal:execute', 'POST:/payment-bank/list'),
    ('finance:withdrawal:execute', 'POST:/payment-transaction/data/{id}'),
    ('finance:withdrawal:execute', 'POST:/provider-callback-log/page'),
    ('finance:withdrawal:execute', 'POST:/provider-callback-log/payload/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/confirm-transfer-failed/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/initiate-transfer/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/recipient/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/retry-transfer/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/terminate-transfer/{id}'),
    ('finance:withdrawal:execute', 'POST:/withdrawal-admin/transfer-channels/{id}'),
    ('finance:withdrawal:review', 'POST:/withdrawal-admin/approve/{id}'),
    ('finance:withdrawal:review', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:review', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:review', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:review', 'POST:/withdrawal-admin/reject/{id}'),
    ('finance:withdrawal:review', 'POST:/withdrawal-admin/remark/{id}'),
    ('i18n:manager', 'POST:/sys/i18n-message/categories'),
    ('i18n:manager', 'POST:/sys/i18n-message/create'),
    ('i18n:manager', 'POST:/sys/i18n-message/page'),
    ('i18n:manager', 'POST:/sys/i18n-message/remove/{messageKey}'),
    ('i18n:manager', 'POST:/sys/i18n-message/save'),
    ('i18n:manager', 'POST:/sys/i18n-message/values/{messageKey}'),
    ('image:manager', 'POST:/image/page'),
    ('image:manager', 'POST:/image/remove/{id}'),
    ('market:category:manage', 'POST:/market/category/create'),
    ('market:category:manage', 'POST:/market/category/list'),
    ('market:category:manage', 'POST:/market/category/remove/{id}'),
    ('market:category:manage', 'POST:/market/category/update'),
    ('market:product:manage', 'POST:/market/category/list'),
    ('market:product:manage', 'POST:/market/product/create'),
    ('market:product:manage', 'POST:/market/product/page'),
    ('market:product:manage', 'POST:/market/product/remove/{id}'),
    ('market:product:manage', 'POST:/market/product/update'),
    ('rbac:manager', 'POST:/authz/menu/create'),
    ('rbac:manager', 'POST:/authz/menu/remove/{id}'),
    ('rbac:manager', 'POST:/authz/menu/tree'),
    ('rbac:manager', 'POST:/authz/menu/update'),
    ('rbac:manager', 'POST:/authz/permission/cache/clear-all'),
    ('rbac:manager', 'POST:/authz/permission/create'),
    ('rbac:manager', 'POST:/authz/permission/list'),
    ('rbac:manager', 'POST:/authz/permission/remove/{id}'),
    ('rbac:manager', 'POST:/authz/permission/update'),
    ('rbac:manager', 'POST:/authz/role-menu/list/{roleId}'),
    ('rbac:manager', 'POST:/authz/role-menu/save'),
    ('rbac:manager', 'POST:/authz/role-permission/list/{roleId}'),
    ('rbac:manager', 'POST:/authz/role-permission/save'),
    ('rbac:manager', 'POST:/authz/role/create'),
    ('rbac:manager', 'POST:/authz/role/list'),
    ('rbac:manager', 'POST:/authz/role/page'),
    ('rbac:manager', 'POST:/authz/role/remove/{id}'),
    ('rbac:manager', 'POST:/authz/role/update'),
    ('rbac:manager', 'POST:/authz/user-role/list/{userId}'),
    ('rbac:manager', 'POST:/authz/user-role/update'),
    ('rbac:manager', 'POST:/sys/admin/create'),
    ('rbac:manager', 'POST:/sys/admin/page'),
    ('rbac:manager', 'POST:/sys/admin/remove/{id}'),
    ('rbac:manager', 'POST:/sys/admin/roles/save'),
    ('rbac:manager', 'POST:/sys/admin/update'),
    ('rbac:manager', 'POST:/sys/i18n-message/save'),
    ('rbac:manager', 'POST:/sys/i18n-message/values/{messageKey}'),
    ('setting:customer-operations:manage', 'POST:/setting/customer-support/query'),
    ('setting:customer-operations:manage', 'POST:/setting/customer-support/update'),
    ('setting:customer-operations:manage', 'POST:/setting/reg'),
    ('setting:customer-operations:manage', 'POST:/setting/reg/update'),
    ('setting:customer-operations:manage', 'POST:/setting/work'),
    ('setting:customer-operations:manage', 'POST:/setting/work/update'),
    ('setting:log:view', 'POST:/setting/log/page'),
    ('setting:payment-withdrawal:manage', 'POST:/setting/payment'),
    ('setting:payment-withdrawal:manage', 'POST:/setting/payment/update'),
    ('setting:payment-withdrawal:manage', 'POST:/setting/withdrawal'),
    ('setting:payment-withdrawal:manage', 'POST:/setting/withdrawal/update'),
    ('setting:referral-rules:manage', 'POST:/referral-tier/rules'),
    ('setting:referral-rules:manage', 'POST:/referral-tier/update'),
    ('setting:referral-rules:manage', 'POST:/setting/referral-level'),
    ('setting:referral-rules:manage', 'POST:/setting/referral-level/update'),
    ('statistics:viewer', 'POST:/statistics/overview'),
    ('statistics:viewer', 'POST:/statistics/range');

DROP TEMPORARY TABLE IF EXISTS admin_capability_role_menu_seed;
CREATE TEMPORARY TABLE admin_capability_role_menu_seed (
    role_code varchar(255) NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (role_code, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_role_menu_seed (role_code, menu_name)
VALUES
    ('admin', 'Dashboard'),
    ('admin', 'Profile'),
    ('content:about-us:manage', 'AboutUs'),
    ('content:about-us:manage', 'AboutUsUpdate'),
    ('content:about-us:manage', 'Content'),
    ('content:announcement:manage', 'Announcement'),
    ('content:announcement:manage', 'AnnouncementCreate'),
    ('content:announcement:manage', 'AnnouncementDisable'),
    ('content:announcement:manage', 'AnnouncementEnable'),
    ('content:announcement:manage', 'AnnouncementRemove'),
    ('content:announcement:manage', 'AnnouncementUpdate'),
    ('content:announcement:manage', 'Content'),
    ('content:banner:manage', 'Banner'),
    ('content:banner:manage', 'BannerCreate'),
    ('content:banner:manage', 'BannerDisable'),
    ('content:banner:manage', 'BannerEnable'),
    ('content:banner:manage', 'BannerRemove'),
    ('content:banner:manage', 'BannerUpdate'),
    ('content:banner:manage', 'Content'),
    ('content:news:manage', 'Content'),
    ('content:news:manage', 'News'),
    ('content:news:manage', 'NewsCreate'),
    ('content:news:manage', 'NewsDisable'),
    ('content:news:manage', 'NewsEnable'),
    ('content:news:manage', 'NewsRemove'),
    ('content:news:manage', 'NewsUpdate'),
    ('content:news:manage', 'NewsViewCount'),
    ('customer-ledger:viewer', 'Finance'),
    ('customer-ledger:viewer', 'Ledger'),
    ('customer:account:manage', 'Customer'),
    ('customer:account:manage', 'CustomerList'),
    ('customer:account:manage', 'CustomerReplacePassword'),
    ('customer:account:manage', 'CustomerResetPaymentPassword'),
    ('customer:account:manage', 'CustomerUpdateRealCustomer'),
    ('customer:account:manage', 'CustomerUpdateStatus'),
    ('customer:balance-and-earning:manage', 'Customer'),
    ('customer:balance-and-earning:manage', 'CustomerBalanceAdd'),
    ('customer:balance-and-earning:manage', 'CustomerBalanceDeduct'),
    ('customer:balance-and-earning:manage', 'CustomerDailyEarningRate'),
    ('customer:balance-and-earning:manage', 'CustomerList'),
    ('customer:referral:manage', 'Customer'),
    ('customer:referral:manage', 'CustomerList'),
    ('customer:referral:manage', 'CustomerReferralTierAutomatic'),
    ('customer:referral:manage', 'CustomerReferralTierUpdate'),
    ('customer:withdrawal-account:manage', 'Customer'),
    ('customer:withdrawal-account:manage', 'CustomerList'),
    ('customer:withdrawal-account:manage', 'CustomerWithdrawalAccount'),
    ('finance:deposit-amount:manage', 'DepositAmount'),
    ('finance:deposit-amount:manage', 'DepositAmountCreate'),
    ('finance:deposit-amount:manage', 'DepositAmountRemove'),
    ('finance:deposit-amount:manage', 'DepositAmountUpdate'),
    ('finance:deposit-amount:manage', 'Finance'),
    ('finance:deposit:process', 'Customer'),
    ('finance:deposit:process', 'Deposit'),
    ('finance:deposit:process', 'DepositComplete'),
    ('finance:deposit:process', 'PaymentTransactionData'),
    ('finance:deposit:process', 'ProviderCallbackLog'),
    ('finance:deposit:process', 'ProviderCallbackPayload'),
    ('finance:deposit:view', 'Customer'),
    ('finance:deposit:view', 'Deposit'),
    ('finance:payment-bank:manage', 'Finance'),
    ('finance:payment-bank:manage', 'PaymentBank'),
    ('finance:payment-bank:manage', 'PaymentBankCreate'),
    ('finance:payment-bank:manage', 'PaymentBankImport'),
    ('finance:payment-bank:manage', 'PaymentBankUpdate'),
    ('finance:payment-channel:manage', 'Finance'),
    ('finance:payment-channel:manage', 'PaymentChannel'),
    ('finance:payment-channel:manage', 'PaymentChannelCreate'),
    ('finance:payment-channel:manage', 'PaymentChannelUpdate'),
    ('finance:payment-transaction-diagnostics:view', 'Customer'),
    ('finance:payment-transaction-diagnostics:view', 'Finance'),
    ('finance:payment-transaction-diagnostics:view', 'PaymentTransaction'),
    ('finance:payment-transaction-diagnostics:view', 'PaymentTransactionData'),
    ('finance:payment-transaction-diagnostics:view', 'ProviderCallbackLog'),
    ('finance:payment-transaction-diagnostics:view', 'ProviderCallbackPayload'),
    ('finance:withdrawal-amount:manage', 'Finance'),
    ('finance:withdrawal-amount:manage', 'WithdrawalAmount'),
    ('finance:withdrawal-amount:manage', 'WithdrawalAmountCreate'),
    ('finance:withdrawal-amount:manage', 'WithdrawalAmountRemove'),
    ('finance:withdrawal-amount:manage', 'WithdrawalAmountUpdate'),
    ('finance:withdrawal:execute', 'Customer'),
    ('finance:withdrawal:execute', 'PaymentTransactionData'),
    ('finance:withdrawal:execute', 'ProviderCallbackLog'),
    ('finance:withdrawal:execute', 'ProviderCallbackPayload'),
    ('finance:withdrawal:execute', 'Withdrawal'),
    ('finance:withdrawal:execute', 'WithdrawalRecipient'),
    ('finance:withdrawal:execute', 'WithdrawalTerminate'),
    ('finance:withdrawal:execute', 'WithdrawalTransfer'),
    ('finance:withdrawal:execute', 'WithdrawalTransferAcknowledged'),
    ('finance:withdrawal:execute', 'WithdrawalTransferFailed'),
    ('finance:withdrawal:execute', 'WithdrawalTransferSucceeded'),
    ('finance:withdrawal:review', 'Customer'),
    ('finance:withdrawal:review', 'Withdrawal'),
    ('finance:withdrawal:review', 'WithdrawalApprove'),
    ('finance:withdrawal:review', 'WithdrawalReject'),
    ('finance:withdrawal:review', 'WithdrawalRemark'),
    ('i18n:manager', 'I18nMessage'),
    ('i18n:manager', 'I18nMessageRemove'),
    ('i18n:manager', 'I18nMessageSave'),
    ('i18n:manager', 'System'),
    ('image:manager', 'Image'),
    ('image:manager', 'ImageRemove'),
    ('image:manager', 'System'),
    ('market:category:manage', 'MarketManagement'),
    ('market:category:manage', 'ProductCategory'),
    ('market:category:manage', 'ProductCategoryCreate'),
    ('market:category:manage', 'ProductCategoryRemove'),
    ('market:category:manage', 'ProductCategoryUpdate'),
    ('market:product:manage', 'MarketManagement'),
    ('market:product:manage', 'Product'),
    ('market:product:manage', 'ProductCreate'),
    ('market:product:manage', 'ProductRemove'),
    ('market:product:manage', 'ProductUpdate'),
    ('rbac:manager', 'Admin'),
    ('rbac:manager', 'AdminCreate'),
    ('rbac:manager', 'AdminRemove'),
    ('rbac:manager', 'AdminRole'),
    ('rbac:manager', 'AdminUpdate'),
    ('rbac:manager', 'Menu'),
    ('rbac:manager', 'MenuCreate'),
    ('rbac:manager', 'MenuRemove'),
    ('rbac:manager', 'MenuUpdate'),
    ('rbac:manager', 'Permission'),
    ('rbac:manager', 'PermissionCreate'),
    ('rbac:manager', 'PermissionRemove'),
    ('rbac:manager', 'PermissionUpdate'),
    ('rbac:manager', 'Role'),
    ('rbac:manager', 'RoleCreate'),
    ('rbac:manager', 'RoleMenu'),
    ('rbac:manager', 'RolePermission'),
    ('rbac:manager', 'RoleRemove'),
    ('rbac:manager', 'RoleUpdate'),
    ('rbac:manager', 'System'),
    ('setting:customer-operations:manage', 'CustomerSupportSetting'),
    ('setting:customer-operations:manage', 'CustomerSupportSettingUpdate'),
    ('setting:customer-operations:manage', 'RegSetting'),
    ('setting:customer-operations:manage', 'RegSettingUpdate'),
    ('setting:customer-operations:manage', 'System'),
    ('setting:customer-operations:manage', 'WorkSetting'),
    ('setting:customer-operations:manage', 'WorkSettingUpdate'),
    ('setting:log:view', 'SettingLog'),
    ('setting:log:view', 'System'),
    ('setting:payment-withdrawal:manage', 'PaymentSetting'),
    ('setting:payment-withdrawal:manage', 'PaymentSettingUpdate'),
    ('setting:payment-withdrawal:manage', 'System'),
    ('setting:payment-withdrawal:manage', 'WithdrawalSetting'),
    ('setting:payment-withdrawal:manage', 'WithdrawalSettingUpdate'),
    ('setting:referral-rules:manage', 'Finance'),
    ('setting:referral-rules:manage', 'ReferralLevelSetting'),
    ('setting:referral-rules:manage', 'ReferralLevelSettingUpdate'),
    ('setting:referral-rules:manage', 'ReferralTier'),
    ('setting:referral-rules:manage', 'ReferralTierUpdate'),
    ('setting:referral-rules:manage', 'System');

DROP TEMPORARY TABLE IF EXISTS admin_capability_migration_custom_role_seed;
CREATE TEMPORARY TABLE admin_capability_migration_custom_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    name varchar(255) NOT NULL,
    remark varchar(500) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_migration_custom_role_seed (code, name, remark)
VALUES
    ('setting:referral-level:manage', '推荐层级设置管理', '推荐层级设置管理能力');

DROP TEMPORARY TABLE IF EXISTS admin_capability_migration_custom_permission_seed;
CREATE TEMPORARY TABLE admin_capability_migration_custom_permission_seed (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_migration_custom_permission_seed (
    role_code, permission_code
)
VALUES
    ('setting:referral-level:manage', 'POST:/setting/referral-level'),
    ('setting:referral-level:manage', 'POST:/setting/referral-level/update');

DROP TEMPORARY TABLE IF EXISTS admin_capability_migration_custom_menu_seed;
CREATE TEMPORARY TABLE admin_capability_migration_custom_menu_seed (
    role_code varchar(255) NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (role_code, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_migration_custom_menu_seed (role_code, menu_name)
VALUES
    ('setting:referral-level:manage', 'System'),
    ('setting:referral-level:manage', 'ReferralLevelSetting'),
    ('setting:referral-level:manage', 'ReferralLevelSettingUpdate');

DROP TEMPORARY TABLE IF EXISTS admin_capability_retained_role_seed;
CREATE TEMPORARY TABLE admin_capability_retained_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_retained_role_seed (code)
VALUES
    ('admin'),
    ('customer'),
    ('rbac:manager'),
    ('i18n:manager'),
    ('image:manager'),
    ('statistics:viewer'),
    ('customer-ledger:viewer');

DROP TEMPORARY TABLE IF EXISTS admin_capability_retired_role_seed;
CREATE TEMPORARY TABLE admin_capability_retired_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_retired_role_seed (code)
VALUES
    ('setting:manager'),
    ('business-setting:manager'),
    ('support:manager'),
    ('customer:manager'),
    ('finance:manager'),
    ('deposit:manager'),
    ('deposit:operator'),
    ('withdrawal:manager'),
    ('content:manager'),
    ('market:manager'),
    ('payment-channel:viewer');

DROP TEMPORARY TABLE IF EXISTS admin_capability_candidate_role_seed;
CREATE TEMPORARY TABLE admin_capability_candidate_role_seed (
    legacy_role_code varchar(255) NOT NULL,
    target_role_code varchar(255) NOT NULL,
    PRIMARY KEY (legacy_role_code, target_role_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_candidate_role_seed (
    legacy_role_code, target_role_code
)
VALUES
    ('setting:manager', 'setting:customer-operations:manage'),
    ('setting:manager', 'setting:payment-withdrawal:manage'),
    ('setting:manager', 'setting:referral-rules:manage'),
    ('setting:manager', 'setting:log:view'),
    ('business-setting:manager', 'setting:customer-operations:manage'),
    ('business-setting:manager', 'setting:payment-withdrawal:manage'),
    ('business-setting:manager', 'setting:referral-rules:manage'),
    ('business-setting:manager', 'setting:log:view'),
    ('support:manager', 'setting:customer-operations:manage'),
    ('customer:manager', 'customer:account:manage'),
    ('customer:manager', 'customer:balance-and-earning:manage'),
    ('customer:manager', 'customer:referral:manage'),
    ('customer:manager', 'customer:withdrawal-account:manage'),
    ('finance:manager', 'finance:payment-channel:manage'),
    ('finance:manager', 'finance:payment-bank:manage'),
    ('finance:manager', 'finance:deposit-amount:manage'),
    ('finance:manager', 'finance:withdrawal-amount:manage'),
    ('finance:manager', 'finance:deposit:process'),
    ('finance:manager', 'finance:withdrawal:review'),
    ('finance:manager', 'finance:withdrawal:execute'),
    ('finance:manager', 'finance:payment-transaction-diagnostics:view'),
    ('finance:manager', 'customer-ledger:viewer'),
    ('deposit:manager', 'finance:deposit:process'),
    ('deposit:operator', 'finance:deposit:process'),
    ('withdrawal:manager', 'finance:withdrawal:review'),
    ('withdrawal:manager', 'finance:withdrawal:execute'),
    ('content:manager', 'content:banner:manage'),
    ('content:manager', 'content:news:manage'),
    ('content:manager', 'content:announcement:manage'),
    ('content:manager', 'content:about-us:manage'),
    ('market:manager', 'market:category:manage'),
    ('market:manager', 'market:product:manage');

DROP TEMPORARY TABLE IF EXISTS admin_capability_expected_legacy_role;
CREATE TEMPORARY TABLE admin_capability_expected_legacy_role (
    code varchar(255) NOT NULL PRIMARY KEY,
    name varchar(255) NOT NULL,
    remark varchar(500) NOT NULL,
    built_in tinyint(1) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_expected_legacy_role (
    code, name, remark, built_in
)
VALUES
    ('admin', '管理员', '系统管理员', 1),
    ('business-setting:manager', '业务设置管理员', '管理注册、支付、提现、工作计划、推荐层级、设置日志和客户支持设置', 1),
    ('content:manager', '内容管理员', '管理 Banner、News、Announcement 和 About Us', 1),
    ('customer', '客户', '客户基础角色', 1),
    ('customer-ledger:viewer', '客户账本查看员', '查看客户余额账本', 1),
    ('customer:manager', '客户管理员', '查询 Customer 并管理凭据、访问状态和真实客户分类', 1),
    ('deposit:manager', '客户充值', '查询并处理客户充值记录', 1),
    ('deposit:operator', '客户充值操作员', '处理客户充值记录但不查看支付通道配置', 1),
    ('finance:manager', '财务管理员', '管理充值、提现和客户账本', 1),
    ('i18n:manager', '国际化配置管理员', '跨分类维护动态国际化配置', 1),
    ('image:manager', '图片管理员', '管理托管图片', 1),
    ('market:manager', 'Market 管理员', '管理 Product Category 和 Product', 1),
    ('payment-channel:viewer', '支付通道查看员', '仅查看支付通道列表', 0),
    ('rbac:manager', 'RBAC 管理员', '维护后台管理员、角色、权限和菜单', 1),
    ('setting:manager', '设置管理员', '管理 Setting 并查询审计日志', 1),
    ('statistics:viewer', '数据统计查看员', '查看运营统计数据', 1),
    ('support:manager', '客户支持管理员', '管理客户支持设置', 1),
    ('withdrawal:manager', '客户提现', '查询并处理客户提现记录', 1);

DROP TEMPORARY TABLE IF EXISTS admin_capability_expected_legacy_permission;
CREATE TEMPORARY TABLE admin_capability_expected_legacy_permission (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_expected_legacy_permission (
    role_code, permission_code
)
VALUES
    ('admin', 'GET:/sys/admin/menu/access-codes'),
    ('admin', 'GET:/sys/admin/menu/routes'),
    ('admin', 'GET:/sys/admin/role-codes'),
    ('admin', 'GET:/sys/admin/user-info'),
    ('admin', 'POST:/image/finalize'),
    ('admin', 'POST:/image/presign'),
    ('admin', 'POST:/sys/admin/password/update'),
    ('admin', 'POST:/sys/admin/user-info/update'),
    ('admin', 'POST:/sys/i18n-message/bundle/{category}'),
    ('business-setting:manager', 'POST:/setting/customer-support/query'),
    ('business-setting:manager', 'POST:/setting/customer-support/update'),
    ('business-setting:manager', 'POST:/setting/log/page'),
    ('business-setting:manager', 'POST:/setting/payment'),
    ('business-setting:manager', 'POST:/setting/payment/update'),
    ('business-setting:manager', 'POST:/setting/referral-level'),
    ('business-setting:manager', 'POST:/setting/referral-level/update'),
    ('business-setting:manager', 'POST:/setting/reg'),
    ('business-setting:manager', 'POST:/setting/reg/update'),
    ('business-setting:manager', 'POST:/setting/withdrawal'),
    ('business-setting:manager', 'POST:/setting/withdrawal/update'),
    ('business-setting:manager', 'POST:/setting/work'),
    ('business-setting:manager', 'POST:/setting/work/update'),
    ('content:manager', 'POST:/about-us/info'),
    ('content:manager', 'POST:/about-us/update'),
    ('content:manager', 'POST:/announcement/create'),
    ('content:manager', 'POST:/announcement/disable/{id}'),
    ('content:manager', 'POST:/announcement/enable/{id}'),
    ('content:manager', 'POST:/announcement/info/{id}'),
    ('content:manager', 'POST:/announcement/page'),
    ('content:manager', 'POST:/announcement/recipient/search'),
    ('content:manager', 'POST:/announcement/remove/{id}'),
    ('content:manager', 'POST:/announcement/update/{id}'),
    ('content:manager', 'POST:/banner/create'),
    ('content:manager', 'POST:/banner/disable/{id}'),
    ('content:manager', 'POST:/banner/enable/{id}'),
    ('content:manager', 'POST:/banner/page'),
    ('content:manager', 'POST:/banner/remove/{id}'),
    ('content:manager', 'POST:/banner/update/{id}'),
    ('content:manager', 'POST:/news/create'),
    ('content:manager', 'POST:/news/disable/{id}'),
    ('content:manager', 'POST:/news/enable/{id}'),
    ('content:manager', 'POST:/news/page'),
    ('content:manager', 'POST:/news/remove/{id}'),
    ('content:manager', 'POST:/news/update/{id}'),
    ('content:manager', 'POST:/news/view-count/{id}'),
    ('customer', 'GET:/customer/user-info'),
    ('customer', 'POST:/customer-ledger/page'),
    ('customer', 'POST:/customer/password/update'),
    ('customer', 'POST:/customer/payment-password/update'),
    ('customer', 'POST:/customer/profile/update'),
    ('customer', 'POST:/deposit/catalog'),
    ('customer', 'POST:/deposit/continue/{transactionNo}'),
    ('customer', 'POST:/deposit/info/{transactionNo}'),
    ('customer', 'POST:/deposit/initiate'),
    ('customer', 'POST:/deposit/page'),
    ('customer', 'POST:/image/finalize'),
    ('customer', 'POST:/image/presign'),
    ('customer', 'POST:/market/ledger/page'),
    ('customer', 'POST:/market/order/complete-work'),
    ('customer', 'POST:/market/order/page'),
    ('customer', 'POST:/market/order/purchase'),
    ('customer', 'POST:/market/order/transfer-out'),
    ('customer', 'POST:/market/product/summary'),
    ('customer', 'POST:/market/work/config'),
    ('customer', 'POST:/payment-bank/enabled/page'),
    ('customer', 'POST:/referral-level/rates'),
    ('customer', 'POST:/referral-tier/rules'),
    ('customer', 'POST:/team-customer/overview'),
    ('customer', 'POST:/team-customer/page'),
    ('customer', 'POST:/withdrawal-account/bind'),
    ('customer', 'POST:/withdrawal-account/query'),
    ('customer', 'POST:/withdrawal/config'),
    ('customer', 'POST:/withdrawal/info/{id}'),
    ('customer', 'POST:/withdrawal/page'),
    ('customer', 'POST:/withdrawal/submit'),
    ('customer-ledger:viewer', 'POST:/customer-ledger-admin/page'),
    ('customer:manager', 'GET:/customer/info/{id}'),
    ('customer:manager', 'POST:/customer-referral-tier/automatic/{customerId}'),
    ('customer:manager', 'POST:/customer-referral-tier/update/{customerId}'),
    ('customer:manager', 'POST:/customer/balance/add'),
    ('customer:manager', 'POST:/customer/balance/deduct'),
    ('customer:manager', 'POST:/customer/daily-earning-rate/update'),
    ('customer:manager', 'POST:/customer/page'),
    ('customer:manager', 'POST:/customer/password/replace'),
    ('customer:manager', 'POST:/customer/payment-password/reset'),
    ('customer:manager', 'POST:/customer/real-customer/update'),
    ('customer:manager', 'POST:/customer/status/update'),
    ('customer:manager', 'POST:/customer/team/page'),
    ('customer:manager', 'POST:/customer/withdrawal-account/{customerId}'),
    ('customer:manager', 'POST:/customer/withdrawal-account/save'),
    ('deposit:manager', 'POST:/deposit-admin/complete/{transactionNo}'),
    ('deposit:manager', 'POST:/deposit-admin/info/{transactionNo}'),
    ('deposit:manager', 'POST:/deposit-admin/page'),
    ('deposit:manager', 'POST:/deposit-admin/query-order/{transactionNo}'),
    ('deposit:manager', 'POST:/payment-channel/list'),
    ('deposit:manager', 'POST:/payment-transaction/data/{id}'),
    ('deposit:manager', 'POST:/provider-callback-log/page'),
    ('deposit:manager', 'POST:/provider-callback-log/payload/{id}'),
    ('deposit:operator', 'POST:/deposit-admin/complete/{transactionNo}'),
    ('deposit:operator', 'POST:/deposit-admin/info/{transactionNo}'),
    ('deposit:operator', 'POST:/deposit-admin/page'),
    ('deposit:operator', 'POST:/deposit-admin/query-order/{transactionNo}'),
    ('deposit:operator', 'POST:/payment-transaction/data/{id}'),
    ('deposit:operator', 'POST:/provider-callback-log/page'),
    ('deposit:operator', 'POST:/provider-callback-log/payload/{id}'),
    ('finance:manager', 'POST:/customer-ledger-admin/page'),
    ('finance:manager', 'POST:/deposit-admin/complete/{transactionNo}'),
    ('finance:manager', 'POST:/deposit-admin/info/{transactionNo}'),
    ('finance:manager', 'POST:/deposit-admin/page'),
    ('finance:manager', 'POST:/deposit-admin/query-order/{transactionNo}'),
    ('finance:manager', 'POST:/deposit-amount-option/create'),
    ('finance:manager', 'POST:/deposit-amount-option/list'),
    ('finance:manager', 'POST:/deposit-amount-option/remove/{optionId}'),
    ('finance:manager', 'POST:/deposit-amount-option/update/{optionId}'),
    ('finance:manager', 'POST:/payment-bank/create'),
    ('finance:manager', 'POST:/payment-bank/import'),
    ('finance:manager', 'POST:/payment-bank/list'),
    ('finance:manager', 'POST:/payment-bank/page'),
    ('finance:manager', 'POST:/payment-bank/update/{id}'),
    ('finance:manager', 'POST:/payment-channel/create'),
    ('finance:manager', 'POST:/payment-channel/info/{id}'),
    ('finance:manager', 'POST:/payment-channel/list'),
    ('finance:manager', 'POST:/payment-channel/query-mch-balance/{id}'),
    ('finance:manager', 'POST:/payment-channel/update/{id}'),
    ('finance:manager', 'POST:/payment-transaction/data/{id}'),
    ('finance:manager', 'POST:/payment-transaction/page'),
    ('finance:manager', 'POST:/provider-callback-log/page'),
    ('finance:manager', 'POST:/provider-callback-log/payload/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/approve/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/confirm-transfer-failed/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/initiate-transfer/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/page'),
    ('finance:manager', 'POST:/withdrawal-admin/pending-count'),
    ('finance:manager', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('finance:manager', 'POST:/withdrawal-admin/recipient/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/reject/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/remark/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/retry-transfer/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/terminate-transfer/{id}'),
    ('finance:manager', 'POST:/withdrawal-admin/transfer-channels/{id}'),
    ('finance:manager', 'POST:/withdrawal-amount-option/create'),
    ('finance:manager', 'POST:/withdrawal-amount-option/list'),
    ('finance:manager', 'POST:/withdrawal-amount-option/remove/{optionId}'),
    ('finance:manager', 'POST:/withdrawal-amount-option/update/{optionId}'),
    ('i18n:manager', 'POST:/sys/i18n-message/categories'),
    ('i18n:manager', 'POST:/sys/i18n-message/create'),
    ('i18n:manager', 'POST:/sys/i18n-message/page'),
    ('i18n:manager', 'POST:/sys/i18n-message/remove/{messageKey}'),
    ('i18n:manager', 'POST:/sys/i18n-message/save'),
    ('i18n:manager', 'POST:/sys/i18n-message/values/{messageKey}'),
    ('image:manager', 'POST:/image/page'),
    ('image:manager', 'POST:/image/remove/{id}'),
    ('market:manager', 'POST:/market/category/create'),
    ('market:manager', 'POST:/market/category/list'),
    ('market:manager', 'POST:/market/category/remove/{id}'),
    ('market:manager', 'POST:/market/category/update'),
    ('market:manager', 'POST:/market/product/create'),
    ('market:manager', 'POST:/market/product/page'),
    ('market:manager', 'POST:/market/product/remove/{id}'),
    ('market:manager', 'POST:/market/product/update'),
    ('payment-channel:viewer', 'POST:/payment-channel/list'),
    ('rbac:manager', 'POST:/authz/menu/create'),
    ('rbac:manager', 'POST:/authz/menu/remove/{id}'),
    ('rbac:manager', 'POST:/authz/menu/tree'),
    ('rbac:manager', 'POST:/authz/menu/update'),
    ('rbac:manager', 'POST:/authz/permission/cache/clear-all'),
    ('rbac:manager', 'POST:/authz/permission/create'),
    ('rbac:manager', 'POST:/authz/permission/list'),
    ('rbac:manager', 'POST:/authz/permission/remove/{id}'),
    ('rbac:manager', 'POST:/authz/permission/update'),
    ('rbac:manager', 'POST:/authz/role-menu/list/{roleId}'),
    ('rbac:manager', 'POST:/authz/role-menu/save'),
    ('rbac:manager', 'POST:/authz/role-permission/list/{roleId}'),
    ('rbac:manager', 'POST:/authz/role-permission/save'),
    ('rbac:manager', 'POST:/authz/role/create'),
    ('rbac:manager', 'POST:/authz/role/list'),
    ('rbac:manager', 'POST:/authz/role/page'),
    ('rbac:manager', 'POST:/authz/role/remove/{id}'),
    ('rbac:manager', 'POST:/authz/role/update'),
    ('rbac:manager', 'POST:/authz/user-role/list/{userId}'),
    ('rbac:manager', 'POST:/authz/user-role/update'),
    ('rbac:manager', 'POST:/sys/admin/create'),
    ('rbac:manager', 'POST:/sys/admin/page'),
    ('rbac:manager', 'POST:/sys/admin/remove/{id}'),
    ('rbac:manager', 'POST:/sys/admin/roles/save'),
    ('rbac:manager', 'POST:/sys/admin/update'),
    ('rbac:manager', 'POST:/sys/i18n-message/save'),
    ('rbac:manager', 'POST:/sys/i18n-message/values/{messageKey}'),
    ('setting:manager', 'POST:/referral-tier/rules'),
    ('setting:manager', 'POST:/referral-tier/update'),
    ('setting:manager', 'POST:/setting/log/page'),
    ('setting:manager', 'POST:/setting/payment'),
    ('setting:manager', 'POST:/setting/payment/update'),
    ('setting:manager', 'POST:/setting/referral-level'),
    ('setting:manager', 'POST:/setting/referral-level/update'),
    ('setting:manager', 'POST:/setting/reg'),
    ('setting:manager', 'POST:/setting/reg/update'),
    ('setting:manager', 'POST:/setting/withdrawal'),
    ('setting:manager', 'POST:/setting/withdrawal/update'),
    ('statistics:viewer', 'POST:/statistics/overview'),
    ('statistics:viewer', 'POST:/statistics/range'),
    ('support:manager', 'POST:/setting/customer-support/query'),
    ('support:manager', 'POST:/setting/customer-support/update'),
    ('withdrawal:manager', 'POST:/payment-transaction/data/{id}'),
    ('withdrawal:manager', 'POST:/provider-callback-log/page'),
    ('withdrawal:manager', 'POST:/provider-callback-log/payload/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/approve/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-failed/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/info/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/initiate-transfer/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/page'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/pending-count'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/recipient/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/reject/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/remark/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/retry-transfer/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/terminate-transfer/{id}'),
    ('withdrawal:manager', 'POST:/withdrawal-admin/transfer-channels/{id}');

DROP TEMPORARY TABLE IF EXISTS admin_capability_expected_legacy_menu;
CREATE TEMPORARY TABLE admin_capability_expected_legacy_menu (
    role_code varchar(255) NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (role_code, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_expected_legacy_menu (role_code, menu_name)
VALUES
    ('admin', 'Dashboard'),
    ('admin', 'Profile'),
    ('business-setting:manager', 'CustomerSupportSetting'),
    ('business-setting:manager', 'CustomerSupportSettingUpdate'),
    ('business-setting:manager', 'PaymentSetting'),
    ('business-setting:manager', 'PaymentSettingUpdate'),
    ('business-setting:manager', 'ReferralLevelSetting'),
    ('business-setting:manager', 'ReferralLevelSettingUpdate'),
    ('business-setting:manager', 'RegSetting'),
    ('business-setting:manager', 'RegSettingUpdate'),
    ('business-setting:manager', 'SettingLog'),
    ('business-setting:manager', 'System'),
    ('business-setting:manager', 'WithdrawalSetting'),
    ('business-setting:manager', 'WithdrawalSettingUpdate'),
    ('business-setting:manager', 'WorkSetting'),
    ('business-setting:manager', 'WorkSettingUpdate'),
    ('content:manager', 'AboutUs'),
    ('content:manager', 'AboutUsUpdate'),
    ('content:manager', 'Announcement'),
    ('content:manager', 'AnnouncementCreate'),
    ('content:manager', 'AnnouncementDisable'),
    ('content:manager', 'AnnouncementEnable'),
    ('content:manager', 'AnnouncementRemove'),
    ('content:manager', 'AnnouncementUpdate'),
    ('content:manager', 'Banner'),
    ('content:manager', 'BannerCreate'),
    ('content:manager', 'BannerDisable'),
    ('content:manager', 'BannerEnable'),
    ('content:manager', 'BannerRemove'),
    ('content:manager', 'BannerUpdate'),
    ('content:manager', 'Content'),
    ('content:manager', 'News'),
    ('content:manager', 'NewsCreate'),
    ('content:manager', 'NewsDisable'),
    ('content:manager', 'NewsEnable'),
    ('content:manager', 'NewsRemove'),
    ('content:manager', 'NewsUpdate'),
    ('content:manager', 'NewsViewCount'),
    ('customer-ledger:viewer', 'Finance'),
    ('customer-ledger:viewer', 'Ledger'),
    ('customer:manager', 'Customer'),
    ('customer:manager', 'CustomerBalanceAdd'),
    ('customer:manager', 'CustomerBalanceDeduct'),
    ('customer:manager', 'CustomerDailyEarningRate'),
    ('customer:manager', 'CustomerList'),
    ('customer:manager', 'CustomerReferralTierAutomatic'),
    ('customer:manager', 'CustomerReferralTierUpdate'),
    ('customer:manager', 'CustomerReplacePassword'),
    ('customer:manager', 'CustomerResetPaymentPassword'),
    ('customer:manager', 'CustomerUpdateRealCustomer'),
    ('customer:manager', 'CustomerUpdateStatus'),
    ('customer:manager', 'CustomerWithdrawalAccount'),
    ('deposit:manager', 'Customer'),
    ('deposit:manager', 'Deposit'),
    ('deposit:manager', 'DepositComplete'),
    ('deposit:manager', 'PaymentTransactionData'),
    ('deposit:manager', 'ProviderCallbackLog'),
    ('deposit:manager', 'ProviderCallbackPayload'),
    ('deposit:operator', 'Customer'),
    ('deposit:operator', 'Deposit'),
    ('deposit:operator', 'DepositComplete'),
    ('deposit:operator', 'PaymentTransactionData'),
    ('deposit:operator', 'ProviderCallbackLog'),
    ('deposit:operator', 'ProviderCallbackPayload'),
    ('finance:manager', 'Customer'),
    ('finance:manager', 'Deposit'),
    ('finance:manager', 'DepositAmount'),
    ('finance:manager', 'DepositAmountCreate'),
    ('finance:manager', 'DepositAmountRemove'),
    ('finance:manager', 'DepositAmountUpdate'),
    ('finance:manager', 'DepositComplete'),
    ('finance:manager', 'Finance'),
    ('finance:manager', 'Ledger'),
    ('finance:manager', 'PaymentBank'),
    ('finance:manager', 'PaymentBankCreate'),
    ('finance:manager', 'PaymentBankImport'),
    ('finance:manager', 'PaymentBankUpdate'),
    ('finance:manager', 'PaymentChannel'),
    ('finance:manager', 'PaymentChannelCreate'),
    ('finance:manager', 'PaymentChannelUpdate'),
    ('finance:manager', 'PaymentTransaction'),
    ('finance:manager', 'PaymentTransactionData'),
    ('finance:manager', 'ProviderCallbackLog'),
    ('finance:manager', 'ProviderCallbackPayload'),
    ('finance:manager', 'Withdrawal'),
    ('finance:manager', 'WithdrawalAmount'),
    ('finance:manager', 'WithdrawalAmountCreate'),
    ('finance:manager', 'WithdrawalAmountRemove'),
    ('finance:manager', 'WithdrawalAmountUpdate'),
    ('finance:manager', 'WithdrawalApprove'),
    ('finance:manager', 'WithdrawalRecipient'),
    ('finance:manager', 'WithdrawalReject'),
    ('finance:manager', 'WithdrawalRemark'),
    ('finance:manager', 'WithdrawalTerminate'),
    ('finance:manager', 'WithdrawalTransfer'),
    ('finance:manager', 'WithdrawalTransferAcknowledged'),
    ('finance:manager', 'WithdrawalTransferFailed'),
    ('finance:manager', 'WithdrawalTransferSucceeded'),
    ('i18n:manager', 'I18nMessage'),
    ('i18n:manager', 'I18nMessageRemove'),
    ('i18n:manager', 'I18nMessageSave'),
    ('i18n:manager', 'System'),
    ('image:manager', 'Image'),
    ('image:manager', 'ImageRemove'),
    ('image:manager', 'System'),
    ('market:manager', 'MarketManagement'),
    ('market:manager', 'Product'),
    ('market:manager', 'ProductCategory'),
    ('market:manager', 'ProductCategoryCreate'),
    ('market:manager', 'ProductCategoryRemove'),
    ('market:manager', 'ProductCategoryUpdate'),
    ('market:manager', 'ProductCreate'),
    ('market:manager', 'ProductRemove'),
    ('market:manager', 'ProductUpdate'),
    ('rbac:manager', 'Admin'),
    ('rbac:manager', 'AdminCreate'),
    ('rbac:manager', 'AdminRemove'),
    ('rbac:manager', 'AdminRole'),
    ('rbac:manager', 'AdminUpdate'),
    ('rbac:manager', 'Menu'),
    ('rbac:manager', 'MenuCreate'),
    ('rbac:manager', 'MenuRemove'),
    ('rbac:manager', 'MenuUpdate'),
    ('rbac:manager', 'Permission'),
    ('rbac:manager', 'PermissionCreate'),
    ('rbac:manager', 'PermissionRemove'),
    ('rbac:manager', 'PermissionUpdate'),
    ('rbac:manager', 'Role'),
    ('rbac:manager', 'RoleCreate'),
    ('rbac:manager', 'RoleMenu'),
    ('rbac:manager', 'RolePermission'),
    ('rbac:manager', 'RoleRemove'),
    ('rbac:manager', 'RoleUpdate'),
    ('rbac:manager', 'System'),
    ('setting:manager', 'Finance'),
    ('setting:manager', 'PaymentSetting'),
    ('setting:manager', 'PaymentSettingUpdate'),
    ('setting:manager', 'ReferralLevelSetting'),
    ('setting:manager', 'ReferralLevelSettingUpdate'),
    ('setting:manager', 'ReferralTier'),
    ('setting:manager', 'ReferralTierUpdate'),
    ('setting:manager', 'RegSetting'),
    ('setting:manager', 'RegSettingUpdate'),
    ('setting:manager', 'SettingLog'),
    ('setting:manager', 'System'),
    ('setting:manager', 'WithdrawalSetting'),
    ('setting:manager', 'WithdrawalSettingUpdate'),
    ('support:manager', 'CustomerSupportSetting'),
    ('support:manager', 'CustomerSupportSettingUpdate'),
    ('support:manager', 'System'),
    ('withdrawal:manager', 'Customer'),
    ('withdrawal:manager', 'PaymentTransactionData'),
    ('withdrawal:manager', 'ProviderCallbackLog'),
    ('withdrawal:manager', 'ProviderCallbackPayload'),
    ('withdrawal:manager', 'Withdrawal'),
    ('withdrawal:manager', 'WithdrawalApprove'),
    ('withdrawal:manager', 'WithdrawalRecipient'),
    ('withdrawal:manager', 'WithdrawalReject'),
    ('withdrawal:manager', 'WithdrawalRemark'),
    ('withdrawal:manager', 'WithdrawalTerminate'),
    ('withdrawal:manager', 'WithdrawalTransfer'),
    ('withdrawal:manager', 'WithdrawalTransferAcknowledged'),
    ('withdrawal:manager', 'WithdrawalTransferFailed'),
    ('withdrawal:manager', 'WithdrawalTransferSucceeded');

DROP TEMPORARY TABLE IF EXISTS admin_capability_migration_issue;
CREATE TEMPORARY TABLE admin_capability_migration_issue (
    issue_type varchar(80) NOT NULL,
    source_id varchar(500) NOT NULL,
    PRIMARY KEY (issue_type, source_id)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'TARGET_ROLE_CATALOG_SIZE',
       CONCAT(counts.role_count, ':', counts.permission_count, ':',
              counts.menu_count)
  FROM (
       SELECT (SELECT COUNT(*) FROM admin_capability_role_seed) AS role_count,
              (SELECT COUNT(*) FROM admin_capability_role_permission_seed)
                  AS permission_count,
              (SELECT COUNT(*) FROM admin_capability_role_menu_seed)
                  AS menu_count
  ) counts
 WHERE counts.role_count <> 30
    OR counts.permission_count <> 203
    OR counts.menu_count <> 153;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_CATALOG_SIZE',
       CONCAT(counts.role_count, ':', counts.permission_count, ':',
              counts.menu_count)
  FROM (
       SELECT (SELECT COUNT(*) FROM admin_capability_expected_legacy_role)
                  AS role_count,
              (SELECT COUNT(*) FROM admin_capability_expected_legacy_permission)
                  AS permission_count,
              (SELECT COUNT(*) FROM admin_capability_expected_legacy_menu)
                  AS menu_count
  ) counts
 WHERE counts.role_count <> 18
    OR counts.permission_count <> 224
    OR counts.menu_count <> 164;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_ROLE_CARDINALITY', expected.code
  FROM admin_capability_expected_legacy_role expected
  LEFT JOIN az_role role
    ON role.code = expected.code
   AND role.del = 0
 GROUP BY expected.code
HAVING COUNT(role.id) <> 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_ROLE_METADATA',
       CONCAT(role.code, ':', role.name, ':', role.built_in)
  FROM az_role role
  JOIN admin_capability_expected_legacy_role expected
    ON expected.code = role.code
 WHERE role.del = 0
   AND (
       role.name <> expected.name
       OR COALESCE(role.remark, '') <> expected.remark
       OR role.built_in <> expected.built_in
   );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'UNEXPECTED_BUILT_IN_ROLE', role.code
  FROM az_role role
  LEFT JOIN admin_capability_expected_legacy_role expected
    ON expected.code = role.code
 WHERE role.del = 0
   AND role.built_in = 1
   AND expected.code IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'TARGET_ROLE_CODE_CONFLICT', seed.code
  FROM admin_capability_role_seed seed
  LEFT JOIN admin_capability_retained_role_seed retained
    ON retained.code = seed.code
 WHERE retained.code IS NULL
   AND EXISTS (
       SELECT 1 FROM az_role role WHERE role.code = seed.code
   );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'TARGET_ROLE_CODE_CONFLICT', seed.code
  FROM admin_capability_migration_custom_role_seed seed
 WHERE EXISTS (
       SELECT 1 FROM az_role role WHERE role.code = seed.code
   );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'REQUIRED_PERMISSION_MISSING', seed.permission_code
  FROM (
       SELECT permission_code FROM admin_capability_role_permission_seed
       UNION
       SELECT permission_code
         FROM admin_capability_migration_custom_permission_seed
  ) seed
  LEFT JOIN az_permission permission
    ON permission.code = seed.permission_code
   AND permission.del = 0
 WHERE permission.id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'REQUIRED_MENU_MISSING', seed.menu_name
  FROM (
       SELECT menu_name FROM admin_capability_role_menu_seed
       UNION
       SELECT menu_name FROM admin_capability_migration_custom_menu_seed
  ) seed
  LEFT JOIN az_menu menu
    ON menu.name = seed.menu_name
   AND menu.del = 0
 WHERE menu.id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_PERMISSION_MISSING',
       CONCAT(expected.role_code, ':', expected.permission_code)
  FROM admin_capability_expected_legacy_permission expected
 WHERE NOT EXISTS (
       SELECT 1
         FROM az_role role
         JOIN az_role_permission binding
           ON binding.role_id = role.id
          AND binding.del = 0
         JOIN az_permission permission
           ON permission.id = binding.permission_id
          AND permission.del = 0
        WHERE role.code = expected.role_code
          AND role.del = 0
          AND permission.code = expected.permission_code
 );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_PERMISSION_EXTRA',
       CONCAT(role.code, ':', permission.code)
  FROM az_role role
  JOIN admin_capability_expected_legacy_role expected_role
    ON expected_role.code = role.code
  JOIN az_role_permission binding
    ON binding.role_id = role.id
   AND binding.del = 0
  JOIN az_permission permission
    ON permission.id = binding.permission_id
   AND permission.del = 0
  LEFT JOIN admin_capability_expected_legacy_permission expected
    ON expected.role_code = role.code
   AND expected.permission_code = permission.code
 WHERE role.del = 0
   AND expected.role_code IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_MENU_MISSING',
       CONCAT(expected.role_code, ':', expected.menu_name)
  FROM admin_capability_expected_legacy_menu expected
 WHERE NOT EXISTS (
       SELECT 1
         FROM az_role role
         JOIN az_role_menu binding
           ON binding.role_id = role.id
          AND binding.del = 0
         JOIN az_menu menu
           ON menu.id = binding.menu_id
          AND menu.del = 0
        WHERE role.code = expected.role_code
          AND role.del = 0
          AND menu.name = expected.menu_name
 );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_MENU_EXTRA', CONCAT(role.code, ':', menu.name)
  FROM az_role role
  JOIN admin_capability_expected_legacy_role expected_role
    ON expected_role.code = role.code
  JOIN az_role_menu binding
    ON binding.role_id = role.id
   AND binding.del = 0
  JOIN az_menu menu
    ON menu.id = binding.menu_id
   AND menu.del = 0
  LEFT JOIN admin_capability_expected_legacy_menu expected
    ON expected.role_code = role.code
   AND expected.menu_name = menu.name
 WHERE role.del = 0
   AND expected.role_code IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DUPLICATE_USER_ROLE', CONCAT(user_id, ':', role_id)
  FROM az_user_role
 WHERE del = 0
 GROUP BY user_id, role_id
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DUPLICATE_ROLE_CODE', code
  FROM az_role
 WHERE del = 0
 GROUP BY code
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DUPLICATE_PERMISSION_CODE', code
  FROM az_permission
 WHERE del = 0
 GROUP BY code
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DUPLICATE_MENU_NAME', name
  FROM az_menu
 WHERE del = 0
 GROUP BY name
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DUPLICATE_ROLE_PERMISSION', CONCAT(role_id, ':', permission_id)
  FROM az_role_permission
 WHERE del = 0
 GROUP BY role_id, permission_id
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DUPLICATE_ROLE_MENU', CONCAT(role_id, ':', menu_id)
  FROM az_role_menu
 WHERE del = 0
 GROUP BY role_id, menu_id
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DANGLING_USER_ROLE', CAST(binding.id AS CHAR)
  FROM az_user_role binding
  LEFT JOIN az_user rbac_user ON rbac_user.id = binding.user_id
  LEFT JOIN az_role role ON role.id = binding.role_id
 WHERE binding.del = 0
   AND (rbac_user.id IS NULL OR role.id IS NULL);

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DANGLING_ROLE_PERMISSION', CAST(binding.id AS CHAR)
  FROM az_role_permission binding
  LEFT JOIN az_role role ON role.id = binding.role_id
  LEFT JOIN az_permission permission ON permission.id = binding.permission_id
 WHERE binding.del = 0
   AND (role.id IS NULL OR permission.id IS NULL);

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DANGLING_ROLE_MENU', CAST(binding.id AS CHAR)
  FROM az_role_menu binding
  LEFT JOIN az_role role ON role.id = binding.role_id
  LEFT JOIN az_menu menu ON menu.id = binding.menu_id
 WHERE binding.del = 0
   AND (role.id IS NULL OR menu.id IS NULL);

SELECT 'INACTIVE_TARGET_ROLE_PERMISSION' AS report_type,
       binding.id AS binding_id,
       role.code AS role_code,
       permission.code AS permission_code
  FROM az_role_permission binding
  JOIN az_role role ON role.id = binding.role_id
  JOIN az_permission permission ON permission.id = binding.permission_id
 WHERE binding.del = 0
   AND (role.del <> 0 OR permission.del <> 0)
 ORDER BY binding.id;

SELECT 'INACTIVE_TARGET_ROLE_MENU' AS report_type,
       binding.id AS binding_id,
       role.code AS role_code,
       menu.name AS menu_name
  FROM az_role_menu binding
  JOIN az_role role ON role.id = binding.role_id
  JOIN az_menu menu ON menu.id = binding.menu_id
 WHERE binding.del = 0
   AND (role.del <> 0 OR menu.del <> 0)
 ORDER BY binding.id;

DROP TEMPORARY TABLE IF EXISTS admin_capability_affected_subject;
CREATE TEMPORARY TABLE admin_capability_affected_subject (
    user_id bigint NOT NULL PRIMARY KEY,
    allows_payment_bank_list tinyint(1) NOT NULL DEFAULT 0,
    has_referral_source tinyint(1) NOT NULL DEFAULT 0
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_affected_subject (user_id)
SELECT DISTINCT binding.user_id
  FROM az_user_role binding
  JOIN az_role role
    ON role.id = binding.role_id
   AND role.del = 0
  JOIN admin_capability_retired_role_seed retired
    ON retired.code = role.code
 WHERE binding.del = 0;

DROP TEMPORARY TABLE IF EXISTS admin_capability_before_legacy_binding;
CREATE TEMPORARY TABLE admin_capability_before_legacy_binding (
    user_id bigint NOT NULL,
    role_code varchar(255) NOT NULL,
    PRIMARY KEY (user_id, role_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_before_legacy_binding (user_id, role_code)
SELECT binding.user_id, role.code
  FROM az_user_role binding
  JOIN az_role role
    ON role.id = binding.role_id
   AND role.del = 0
  JOIN admin_capability_retired_role_seed retired
    ON retired.code = role.code
 WHERE binding.del = 0;

UPDATE admin_capability_affected_subject affected
JOIN (
     SELECT user_id,
            MAX(role_code IN (
                'customer:manager', 'withdrawal:manager'
            )) AS allows_payment_bank_list,
            MAX(role_code IN (
                'business-setting:manager', 'setting:manager'
            )) AS has_referral_source
       FROM admin_capability_before_legacy_binding
      GROUP BY user_id
) flags ON flags.user_id = affected.user_id
SET affected.allows_payment_bank_list = flags.allows_payment_bank_list,
    affected.has_referral_source = flags.has_referral_source;

DROP TEMPORARY TABLE IF EXISTS admin_capability_before_permission;
CREATE TEMPORARY TABLE admin_capability_before_permission (
    user_id bigint NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (user_id, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_before_permission (user_id, permission_code)
SELECT DISTINCT user_binding.user_id, permission.code
  FROM az_user_role user_binding
  JOIN az_role role
    ON role.id = user_binding.role_id
   AND role.del = 0
  JOIN az_role_permission role_binding
    ON role_binding.role_id = role.id
   AND role_binding.del = 0
  JOIN az_permission permission
    ON permission.id = role_binding.permission_id
   AND permission.del = 0
 WHERE user_binding.del = 0;

DROP TEMPORARY TABLE IF EXISTS admin_capability_before_menu;
CREATE TEMPORARY TABLE admin_capability_before_menu (
    user_id bigint NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (user_id, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_before_menu (user_id, menu_name)
SELECT DISTINCT user_binding.user_id, menu.name
  FROM az_user_role user_binding
  JOIN az_role role
    ON role.id = user_binding.role_id
   AND role.del = 0
  JOIN az_role_menu role_binding
    ON role_binding.role_id = role.id
   AND role_binding.del = 0
  JOIN az_menu menu
    ON menu.id = role_binding.menu_id
   AND menu.del = 0
 WHERE user_binding.del = 0;

DROP TEMPORARY TABLE IF EXISTS admin_capability_complete_referral_permission;
CREATE TEMPORARY TABLE admin_capability_complete_referral_permission (
    user_id bigint NOT NULL PRIMARY KEY
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_complete_referral_permission (user_id)
SELECT affected.user_id
  FROM admin_capability_affected_subject affected
  JOIN admin_capability_before_permission before_permission
    ON before_permission.user_id = affected.user_id
   AND before_permission.permission_code IN (
       'POST:/setting/referral-level',
       'POST:/setting/referral-level/update',
       'POST:/referral-tier/rules',
       'POST:/referral-tier/update'
   )
 GROUP BY affected.user_id
HAVING COUNT(DISTINCT before_permission.permission_code) = 4;

DROP TEMPORARY TABLE IF EXISTS admin_capability_complete_referral_menu;
CREATE TEMPORARY TABLE admin_capability_complete_referral_menu (
    user_id bigint NOT NULL PRIMARY KEY
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_complete_referral_menu (user_id)
SELECT affected.user_id
  FROM admin_capability_affected_subject affected
  JOIN admin_capability_before_menu before_menu
    ON before_menu.user_id = affected.user_id
   AND before_menu.menu_name IN (
       'System', 'ReferralLevelSetting', 'ReferralLevelSettingUpdate',
       'Finance', 'ReferralTier', 'ReferralTierUpdate'
   )
 GROUP BY affected.user_id
HAVING COUNT(DISTINCT before_menu.menu_name) = 6;

DROP TEMPORARY TABLE IF EXISTS admin_capability_target_assignment;
CREATE TEMPORARY TABLE admin_capability_target_assignment (
    user_id bigint NOT NULL,
    role_code varchar(255) NOT NULL,
    PRIMARY KEY (user_id, role_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO admin_capability_target_assignment (user_id, role_code)
SELECT affected.user_id, candidate.target_role_code
  FROM admin_capability_affected_subject affected
  JOIN admin_capability_before_legacy_binding source_binding
    ON source_binding.user_id = affected.user_id
  JOIN admin_capability_candidate_role_seed candidate
    ON candidate.legacy_role_code = source_binding.role_code
 WHERE NOT EXISTS (
       SELECT 1
         FROM admin_capability_role_permission_seed target_permission
        WHERE target_permission.role_code = candidate.target_role_code
          AND NOT EXISTS (
              SELECT 1
                FROM admin_capability_before_permission before_permission
               WHERE before_permission.user_id = affected.user_id
                 AND before_permission.permission_code =
                     target_permission.permission_code
          )
          AND NOT (
              target_permission.permission_code = 'POST:/payment-bank/list'
              AND affected.allows_payment_bank_list = 1
          )
 )
   AND NOT EXISTS (
       SELECT 1
         FROM admin_capability_role_menu_seed target_menu
        WHERE target_menu.role_code = candidate.target_role_code
          AND NOT EXISTS (
              SELECT 1
                FROM admin_capability_before_menu before_menu
               WHERE before_menu.user_id = affected.user_id
                 AND before_menu.menu_name = target_menu.menu_name
          )
   );

INSERT IGNORE INTO admin_capability_target_assignment (user_id, role_code)
SELECT affected.user_id, custom_role.code
  FROM admin_capability_affected_subject affected
  CROSS JOIN admin_capability_migration_custom_role_seed custom_role
  LEFT JOIN admin_capability_complete_referral_permission full_permission
    ON full_permission.user_id = affected.user_id
  LEFT JOIN admin_capability_complete_referral_menu full_menu
    ON full_menu.user_id = affected.user_id
 WHERE affected.has_referral_source = 1
   AND (full_permission.user_id IS NULL OR full_menu.user_id IS NULL)
   AND NOT EXISTS (
       SELECT 1
         FROM admin_capability_migration_custom_permission_seed custom_permission
        WHERE NOT EXISTS (
              SELECT 1
                FROM admin_capability_before_permission before_permission
               WHERE before_permission.user_id = affected.user_id
                 AND before_permission.permission_code =
                     custom_permission.permission_code
        )
   )
   AND NOT EXISTS (
       SELECT 1
         FROM admin_capability_migration_custom_menu_seed custom_menu
        WHERE NOT EXISTS (
              SELECT 1
                FROM admin_capability_before_menu before_menu
               WHERE before_menu.user_id = affected.user_id
                 AND before_menu.menu_name = custom_menu.menu_name
        )
   );

DROP TEMPORARY TABLE IF EXISTS admin_capability_projected_permission;
CREATE TEMPORARY TABLE admin_capability_projected_permission (
    user_id bigint NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (user_id, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO admin_capability_projected_permission (
    user_id, permission_code
)
SELECT user_binding.user_id, permission.code
  FROM az_user_role user_binding
  JOIN az_role role
    ON role.id = user_binding.role_id
   AND role.del = 0
  JOIN az_role_permission role_binding
    ON role_binding.role_id = role.id
   AND role_binding.del = 0
  JOIN az_permission permission
    ON permission.id = role_binding.permission_id
   AND permission.del = 0
  LEFT JOIN admin_capability_retired_role_seed retired
    ON retired.code = role.code
 WHERE user_binding.del = 0
   AND retired.code IS NULL;

INSERT IGNORE INTO admin_capability_projected_permission (
    user_id, permission_code
)
SELECT assignment.user_id, target.permission_code
  FROM admin_capability_target_assignment assignment
  JOIN (
       SELECT role_code, permission_code
         FROM admin_capability_role_permission_seed
       UNION ALL
       SELECT role_code, permission_code
         FROM admin_capability_migration_custom_permission_seed
  ) target ON target.role_code = assignment.role_code;

DROP TEMPORARY TABLE IF EXISTS admin_capability_projected_menu;
CREATE TEMPORARY TABLE admin_capability_projected_menu (
    user_id bigint NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (user_id, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO admin_capability_projected_menu (user_id, menu_name)
SELECT user_binding.user_id, menu.name
  FROM az_user_role user_binding
  JOIN az_role role
    ON role.id = user_binding.role_id
   AND role.del = 0
  JOIN az_role_menu role_binding
    ON role_binding.role_id = role.id
   AND role_binding.del = 0
  JOIN az_menu menu
    ON menu.id = role_binding.menu_id
   AND menu.del = 0
  LEFT JOIN admin_capability_retired_role_seed retired
    ON retired.code = role.code
 WHERE user_binding.del = 0
   AND retired.code IS NULL;

INSERT IGNORE INTO admin_capability_projected_menu (user_id, menu_name)
SELECT assignment.user_id, target.menu_name
  FROM admin_capability_target_assignment assignment
  JOIN (
       SELECT role_code, menu_name FROM admin_capability_role_menu_seed
       UNION ALL
       SELECT role_code, menu_name
         FROM admin_capability_migration_custom_menu_seed
  ) target ON target.role_code = assignment.role_code;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'PROJECTED_PERMISSION_REMOVED',
       CONCAT(before_access.user_id, ':', before_access.permission_code)
  FROM admin_capability_before_permission before_access
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = before_access.user_id
  LEFT JOIN admin_capability_projected_permission projected
    ON projected.user_id = before_access.user_id
   AND projected.permission_code = before_access.permission_code
 WHERE projected.user_id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'PROJECTED_PERMISSION_UNAPPROVED_ADDITION',
       CONCAT(projected.user_id, ':', projected.permission_code)
  FROM admin_capability_projected_permission projected
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = projected.user_id
  LEFT JOIN admin_capability_before_permission before_access
    ON before_access.user_id = projected.user_id
   AND before_access.permission_code = projected.permission_code
 WHERE before_access.user_id IS NULL
   AND NOT (
       projected.permission_code = 'POST:/payment-bank/list'
       AND EXISTS (
           SELECT 1
             FROM admin_capability_before_legacy_binding source_binding
            WHERE source_binding.user_id = projected.user_id
              AND source_binding.role_code IN (
                  'customer:manager', 'withdrawal:manager'
              )
       )
   );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'PROJECTED_MENU_REMOVED',
       CONCAT(before_access.user_id, ':', before_access.menu_name)
  FROM admin_capability_before_menu before_access
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = before_access.user_id
  LEFT JOIN admin_capability_projected_menu projected
    ON projected.user_id = before_access.user_id
   AND projected.menu_name = before_access.menu_name
 WHERE projected.user_id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'PROJECTED_MENU_ADDED',
       CONCAT(projected.user_id, ':', projected.menu_name)
  FROM admin_capability_projected_menu projected
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = projected.user_id
  LEFT JOIN admin_capability_before_menu before_access
    ON before_access.user_id = projected.user_id
   AND before_access.menu_name = projected.menu_name
 WHERE before_access.user_id IS NULL;

SELECT 'CUSTOM_ROLE' AS report_type,
       role.code,
       role.name,
       CASE WHEN role.name LIKE '%员%' THEN 1 ELSE 0 END AS name_contains_yuan,
       COUNT(DISTINCT CASE WHEN permission_binding.del = 0
                           THEN permission_binding.permission_id END)
           AS permission_count,
       COUNT(DISTINCT CASE WHEN menu_binding.del = 0
                           THEN menu_binding.menu_id END)
           AS menu_count,
       COUNT(DISTINCT CASE WHEN user_binding.del = 0
                           THEN user_binding.user_id END)
           AS assignment_count
  FROM az_role role
  LEFT JOIN az_role_permission permission_binding
    ON permission_binding.role_id = role.id
  LEFT JOIN az_role_menu menu_binding
    ON menu_binding.role_id = role.id
  LEFT JOIN az_user_role user_binding
    ON user_binding.role_id = role.id
 WHERE role.del = 0
   AND role.built_in = 0
   AND role.code <> 'payment-channel:viewer'
 GROUP BY role.id, role.code, role.name
 ORDER BY role.code;

SELECT 'CUSTOM_ROLE_SUMMARY' AS report_type,
       COUNT(*) AS custom_role_count
  FROM az_role role
 WHERE role.del = 0
   AND role.built_in = 0
   AND role.code <> 'payment-channel:viewer';

SELECT 'LEGACY_ROLE_FINGERPRINT' AS report_type,
       role.code,
       role.name,
       role.remark,
       role.built_in,
       (SELECT COUNT(*)
          FROM az_role_permission binding
          JOIN az_permission permission
            ON permission.id = binding.permission_id
           AND permission.del = 0
         WHERE binding.role_id = role.id
           AND binding.del = 0) AS permission_count,
       SHA2(COALESCE((
           SELECT GROUP_CONCAT(
                      permission.code
                      ORDER BY permission.code
                      SEPARATOR '\n')
             FROM az_role_permission binding
             JOIN az_permission permission
               ON permission.id = binding.permission_id
              AND permission.del = 0
            WHERE binding.role_id = role.id
              AND binding.del = 0
       ), ''), 256) AS permission_fingerprint,
       (SELECT COUNT(*)
          FROM az_role_menu binding
          JOIN az_menu menu
            ON menu.id = binding.menu_id
           AND menu.del = 0
         WHERE binding.role_id = role.id
           AND binding.del = 0) AS menu_count,
       SHA2(COALESCE((
           SELECT GROUP_CONCAT(
                      menu.name
                      ORDER BY menu.name
                      SEPARATOR '\n')
             FROM az_role_menu binding
             JOIN az_menu menu
               ON menu.id = binding.menu_id
              AND menu.del = 0
            WHERE binding.role_id = role.id
              AND binding.del = 0
       ), ''), 256) AS menu_fingerprint
  FROM az_role role
  JOIN admin_capability_expected_legacy_role expected
    ON expected.code = role.code
 WHERE role.del = 0
 ORDER BY role.code;

SELECT 'SUBJECT_TARGET_ROLE' AS report_type,
       assignment.user_id AS rbac_subject_id,
       assignment.role_code
  FROM admin_capability_target_assignment assignment
 ORDER BY assignment.user_id, assignment.role_code;

SELECT issue_type, source_id
  FROM admin_capability_migration_issue
 ORDER BY issue_type, source_id;

DROP TEMPORARY TABLE IF EXISTS admin_capability_migration_gate;
CREATE TEMPORARY TABLE admin_capability_migration_gate (
    check_value tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_migration_gate (check_value)
SELECT CASE
           WHEN NOT EXISTS (
               SELECT 1 FROM admin_capability_migration_issue
           )
           THEN 1
           ELSE NULL
       END;

SET @admin_capability_migration_transaction_error := NULL;
DROP PROCEDURE IF EXISTS migrate_admin_capability_roles_20260904;

DELIMITER $$
CREATE PROCEDURE migrate_admin_capability_roles_20260904()
BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        GET DIAGNOSTICS CONDITION 1
            @admin_capability_migration_sqlstate = RETURNED_SQLSTATE,
            @admin_capability_migration_message = MESSAGE_TEXT;
        ROLLBACK;
        SET @admin_capability_migration_transaction_error = CONCAT(
            @admin_capability_migration_sqlstate,
            ': ',
            @admin_capability_migration_message
        );
    END;

START TRANSACTION;

INSERT INTO az_role (
    del, create_time, update_time, code, name, remark, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.name, seed.remark, 1
  FROM admin_capability_role_seed seed
 WHERE NOT EXISTS (
       SELECT 1 FROM az_role role WHERE role.code = seed.code
 );

UPDATE az_role role
JOIN admin_capability_role_seed seed ON seed.code = role.code
SET role.del = 0,
    role.name = seed.name,
    role.remark = seed.remark,
    role.built_in = 1,
    role.update_time = UTC_TIMESTAMP(6);

INSERT INTO az_role (
    del, create_time, update_time, code, name, remark, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.name, seed.remark, 0
  FROM admin_capability_migration_custom_role_seed seed;

UPDATE az_role_permission binding
JOIN az_role role ON role.id = binding.role_id
JOIN admin_capability_role_seed role_seed ON role_seed.code = role.code
JOIN az_permission permission ON permission.id = binding.permission_id
LEFT JOIN admin_capability_role_permission_seed seed
  ON seed.role_code = role.code
 AND seed.permission_code = permission.code
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE binding.del = 0
  AND seed.role_code IS NULL;

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
  FROM admin_capability_role_permission_seed seed
  JOIN az_role role
    ON role.code = seed.role_code
   AND role.del = 0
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

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
  FROM admin_capability_migration_custom_permission_seed seed
  JOIN az_role role
    ON role.code = seed.role_code
   AND role.del = 0
  JOIN az_permission permission
    ON permission.code = seed.permission_code
   AND permission.del = 0;

UPDATE az_role_menu binding
JOIN az_role role ON role.id = binding.role_id
JOIN admin_capability_role_seed role_seed ON role_seed.code = role.code
JOIN az_menu menu ON menu.id = binding.menu_id
LEFT JOIN admin_capability_role_menu_seed seed
  ON seed.role_code = role.code
 AND seed.menu_name = menu.name
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE binding.del = 0
  AND seed.role_code IS NULL;

INSERT INTO az_role_menu (
    del, create_time, update_time, role_id, menu_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
  FROM admin_capability_role_menu_seed seed
  JOIN az_role role
    ON role.code = seed.role_code
   AND role.del = 0
  JOIN az_menu menu
    ON menu.name = seed.menu_name
   AND menu.del = 0
 WHERE NOT EXISTS (
       SELECT 1
         FROM az_role_menu binding
        WHERE binding.role_id = role.id
          AND binding.menu_id = menu.id
          AND binding.del = 0
 );

INSERT INTO az_role_menu (
    del, create_time, update_time, role_id, menu_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
  FROM admin_capability_migration_custom_menu_seed seed
  JOIN az_role role
    ON role.code = seed.role_code
   AND role.del = 0
  JOIN az_menu menu
    ON menu.name = seed.menu_name
   AND menu.del = 0;

INSERT INTO az_user_role (
    del, create_time, update_time, user_id, role_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, assignment.user_id, role.id
  FROM admin_capability_target_assignment assignment
  JOIN az_role role
    ON role.code = assignment.role_code
   AND role.del = 0
 WHERE NOT EXISTS (
       SELECT 1
         FROM az_user_role current_binding
        WHERE current_binding.user_id = assignment.user_id
          AND current_binding.role_id = role.id
          AND current_binding.del = 0
 );

UPDATE az_user_role binding
JOIN az_role role ON role.id = binding.role_id
JOIN admin_capability_retired_role_seed retired ON retired.code = role.code
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE binding.del = 0;

UPDATE az_role_permission binding
JOIN az_role role ON role.id = binding.role_id
JOIN admin_capability_retired_role_seed retired ON retired.code = role.code
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE binding.del = 0;

UPDATE az_role_menu binding
JOIN az_role role ON role.id = binding.role_id
JOIN admin_capability_retired_role_seed retired ON retired.code = role.code
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE binding.del = 0;

UPDATE az_role role
JOIN admin_capability_retired_role_seed retired ON retired.code = role.code
SET role.del = 1,
    role.update_time = UTC_TIMESTAMP(6)
WHERE role.del = 0;

DROP TEMPORARY TABLE IF EXISTS admin_capability_after_permission;
CREATE TEMPORARY TABLE admin_capability_after_permission (
    user_id bigint NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (user_id, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_after_permission (user_id, permission_code)
SELECT DISTINCT user_binding.user_id, permission.code
  FROM az_user_role user_binding
  JOIN az_role role
    ON role.id = user_binding.role_id
   AND role.del = 0
  JOIN az_role_permission role_binding
    ON role_binding.role_id = role.id
   AND role_binding.del = 0
  JOIN az_permission permission
    ON permission.id = role_binding.permission_id
   AND permission.del = 0
 WHERE user_binding.del = 0;

DROP TEMPORARY TABLE IF EXISTS admin_capability_after_menu;
CREATE TEMPORARY TABLE admin_capability_after_menu (
    user_id bigint NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (user_id, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_after_menu (user_id, menu_name)
SELECT DISTINCT user_binding.user_id, menu.name
  FROM az_user_role user_binding
  JOIN az_role role
    ON role.id = user_binding.role_id
   AND role.del = 0
  JOIN az_role_menu role_binding
    ON role_binding.role_id = role.id
   AND role_binding.del = 0
  JOIN az_menu menu
    ON menu.id = role_binding.menu_id
   AND menu.del = 0
 WHERE user_binding.del = 0;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'EFFECTIVE_PERMISSION_REMOVED',
       CONCAT(before_access.user_id, ':', before_access.permission_code)
  FROM admin_capability_before_permission before_access
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = before_access.user_id
  LEFT JOIN admin_capability_after_permission after_access
    ON after_access.user_id = before_access.user_id
   AND after_access.permission_code = before_access.permission_code
 WHERE after_access.user_id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'EFFECTIVE_PERMISSION_UNAPPROVED_ADDITION',
       CONCAT(after_access.user_id, ':', after_access.permission_code)
  FROM admin_capability_after_permission after_access
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = after_access.user_id
  LEFT JOIN admin_capability_before_permission before_access
    ON before_access.user_id = after_access.user_id
   AND before_access.permission_code = after_access.permission_code
 WHERE before_access.user_id IS NULL
   AND NOT (
       after_access.permission_code = 'POST:/payment-bank/list'
       AND EXISTS (
           SELECT 1
             FROM admin_capability_before_legacy_binding source_binding
            WHERE source_binding.user_id = after_access.user_id
              AND source_binding.role_code IN (
                  'customer:manager', 'withdrawal:manager'
              )
       )
   );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'EFFECTIVE_MENU_REMOVED',
       CONCAT(before_access.user_id, ':', before_access.menu_name)
  FROM admin_capability_before_menu before_access
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = before_access.user_id
  LEFT JOIN admin_capability_after_menu after_access
    ON after_access.user_id = before_access.user_id
   AND after_access.menu_name = before_access.menu_name
 WHERE after_access.user_id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'EFFECTIVE_MENU_ADDED',
       CONCAT(after_access.user_id, ':', after_access.menu_name)
  FROM admin_capability_after_menu after_access
  JOIN admin_capability_affected_subject affected
    ON affected.user_id = after_access.user_id
  LEFT JOIN admin_capability_before_menu before_access
    ON before_access.user_id = after_access.user_id
   AND before_access.menu_name = after_access.menu_name
 WHERE before_access.user_id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'RETIRED_ROLE_STILL_ACTIVE', role.code
  FROM az_role role
  JOIN admin_capability_retired_role_seed retired ON retired.code = role.code
 WHERE role.del = 0;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'TARGET_ROLE_MISSING', seed.code
  FROM admin_capability_role_seed seed
  LEFT JOIN az_role role
    ON role.code = seed.code
   AND role.del = 0
   AND role.built_in = 1
 WHERE role.id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'TARGET_ROLE_RELATION_COUNT',
       CONCAT(
           (SELECT COUNT(*)
              FROM az_role_permission binding
              JOIN az_role role
                ON role.id = binding.role_id
               AND role.del = 0
               AND role.built_in = 1
             WHERE binding.del = 0),
           ':',
           (SELECT COUNT(*)
              FROM az_role_menu binding
              JOIN az_role role
                ON role.id = binding.role_id
               AND role.del = 0
               AND role.built_in = 1
             WHERE binding.del = 0)
       )
 WHERE (SELECT COUNT(*)
          FROM az_role_permission binding
          JOIN az_role role
            ON role.id = binding.role_id
           AND role.del = 0
           AND role.built_in = 1
         WHERE binding.del = 0) <> 203
    OR (SELECT COUNT(*)
          FROM az_role_menu binding
          JOIN az_role role
            ON role.id = binding.role_id
           AND role.del = 0
           AND role.built_in = 1
         WHERE binding.del = 0) <> 153;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'MIGRATION_CUSTOM_ROLE_MISSING', seed.code
  FROM admin_capability_migration_custom_role_seed seed
  LEFT JOIN az_role role
    ON role.code = seed.code
   AND role.del = 0
   AND role.built_in = 0
 WHERE role.id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'INACTIVE_TARGET_BINDING', CAST(binding_id AS CHAR)
  FROM (
       SELECT permission_binding.id AS binding_id
         FROM az_role_permission permission_binding
         JOIN az_role role ON role.id = permission_binding.role_id
         JOIN az_permission permission
           ON permission.id = permission_binding.permission_id
        WHERE permission_binding.del = 0
          AND (role.del <> 0 OR permission.del <> 0)
       UNION ALL
       SELECT menu_binding.id
         FROM az_role_menu menu_binding
         JOIN az_role role ON role.id = menu_binding.role_id
         JOIN az_menu menu ON menu.id = menu_binding.menu_id
        WHERE menu_binding.del = 0
          AND (role.del <> 0 OR menu.del <> 0)
  ) inactive_target;

SELECT issue_type, source_id
  FROM admin_capability_migration_issue
 ORDER BY issue_type, source_id;

IF EXISTS (SELECT 1 FROM admin_capability_migration_issue) THEN
    ROLLBACK;
    SET @admin_capability_migration_transaction_error =
        'POST_VALIDATION_FAILED';
ELSE
    COMMIT;
END IF;
END$$
DELIMITER ;

CALL migrate_admin_capability_roles_20260904();
DROP PROCEDURE migrate_admin_capability_roles_20260904;

SELECT 'MIGRATION_TRANSACTION' AS report_type,
       CASE
           WHEN @admin_capability_migration_transaction_error IS NULL
           THEN 'COMMITTED'
           ELSE 'ROLLED_BACK'
       END AS transaction_status,
       @admin_capability_migration_transaction_error AS error_detail;

DROP TEMPORARY TABLE IF EXISTS admin_capability_migration_transaction_gate;
CREATE TEMPORARY TABLE admin_capability_migration_transaction_gate (
    check_value tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_migration_transaction_gate (check_value)
SELECT CASE
           WHEN @admin_capability_migration_transaction_error IS NULL
           THEN 1
           ELSE NULL
       END;

SELECT 'MIGRATION_COMPLETE' AS report_type,
       (SELECT COUNT(*) FROM admin_capability_role_seed) AS built_in_role_count,
       (SELECT COUNT(*) FROM admin_capability_affected_subject)
           AS migrated_subject_count;

DROP TEMPORARY TABLE admin_capability_migration_transaction_gate;
DROP TEMPORARY TABLE admin_capability_after_menu;
DROP TEMPORARY TABLE admin_capability_after_permission;
DROP TEMPORARY TABLE admin_capability_migration_gate;
DROP TEMPORARY TABLE admin_capability_projected_menu;
DROP TEMPORARY TABLE admin_capability_projected_permission;
DROP TEMPORARY TABLE admin_capability_target_assignment;
DROP TEMPORARY TABLE admin_capability_before_menu;
DROP TEMPORARY TABLE admin_capability_before_permission;
DROP TEMPORARY TABLE admin_capability_complete_referral_menu;
DROP TEMPORARY TABLE admin_capability_complete_referral_permission;
DROP TEMPORARY TABLE admin_capability_before_legacy_binding;
DROP TEMPORARY TABLE admin_capability_affected_subject;
DROP TEMPORARY TABLE admin_capability_migration_issue;
DROP TEMPORARY TABLE admin_capability_expected_legacy_menu;
DROP TEMPORARY TABLE admin_capability_expected_legacy_permission;
DROP TEMPORARY TABLE admin_capability_expected_legacy_role;
DROP TEMPORARY TABLE admin_capability_candidate_role_seed;
DROP TEMPORARY TABLE admin_capability_retired_role_seed;
DROP TEMPORARY TABLE admin_capability_retained_role_seed;
DROP TEMPORARY TABLE admin_capability_migration_custom_menu_seed;
DROP TEMPORARY TABLE admin_capability_migration_custom_permission_seed;
DROP TEMPORARY TABLE admin_capability_migration_custom_role_seed;
DROP TEMPORARY TABLE admin_capability_role_menu_seed;
DROP TEMPORARY TABLE admin_capability_role_permission_seed;
DROP TEMPORARY TABLE admin_capability_role_seed;
