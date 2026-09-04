-- Test-only Admin RBAC snapshot captured from production-equivalent qint_0903_1.
-- This includes inactive-target relationship remnants created by its upgrade history.

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS legacy_admin_role_fixture;
CREATE TEMPORARY TABLE legacy_admin_role_fixture (
    code varchar(255) NOT NULL PRIMARY KEY,
    name varchar(255) NOT NULL,
    remark varchar(500) NOT NULL,
    built_in tinyint(1) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO legacy_admin_role_fixture (code, name, remark, built_in)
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

INSERT INTO az_role (
    del, create_time, update_time, code, name, remark, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.name, seed.remark, seed.built_in
  FROM legacy_admin_role_fixture seed
 WHERE NOT EXISTS (
       SELECT 1 FROM az_role role WHERE role.code = seed.code
 );

UPDATE az_role role
JOIN legacy_admin_role_fixture seed ON seed.code = role.code
SET role.del = 0,
    role.name = seed.name,
    role.remark = seed.remark,
    role.built_in = seed.built_in,
    role.update_time = UTC_TIMESTAMP(6);

DELETE binding
  FROM az_role_permission binding
  JOIN az_role role ON role.id = binding.role_id
  JOIN legacy_admin_role_fixture seed ON seed.code = role.code;

DROP TEMPORARY TABLE IF EXISTS legacy_admin_role_permission_fixture;
CREATE TEMPORARY TABLE legacy_admin_role_permission_fixture (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO legacy_admin_role_permission_fixture (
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

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
  FROM legacy_admin_role_permission_fixture seed
  JOIN az_role role ON role.code = seed.role_code AND role.del = 0
  JOIN az_permission permission
    ON permission.code = seed.permission_code
   AND permission.del = 0;

DELETE binding
  FROM az_role_menu binding
  JOIN az_role role ON role.id = binding.role_id
  JOIN legacy_admin_role_fixture seed ON seed.code = role.code;

DROP TEMPORARY TABLE IF EXISTS legacy_admin_role_menu_fixture;
CREATE TEMPORARY TABLE legacy_admin_role_menu_fixture (
    role_code varchar(255) NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (role_code, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO legacy_admin_role_menu_fixture (role_code, menu_name)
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

INSERT INTO az_role_menu (
    del, create_time, update_time, role_id, menu_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
  FROM legacy_admin_role_menu_fixture seed
  JOIN az_role role ON role.code = seed.role_code AND role.del = 0
  JOIN az_menu menu ON menu.name = seed.menu_name AND menu.del = 0;

DROP TEMPORARY TABLE IF EXISTS legacy_admin_inactive_permission_fixture;
CREATE TEMPORARY TABLE legacy_admin_inactive_permission_fixture (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    target_identifier varchar(500) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO legacy_admin_inactive_permission_fixture (
    role_code, permission_code, target_identifier
)
VALUES
    ('customer', 'POST:/withdrawal-account/create',
     '/withdrawal-account/create'),
    ('customer', 'POST:/withdrawal-account/list',
     '/withdrawal-account/list'),
    ('customer', 'POST:/withdrawal-account/remove/{id}',
     '/withdrawal-account/remove/{id}'),
    ('customer', 'POST:/withdrawal-account/update/{id}',
     '/withdrawal-account/update/{id}'),
    ('finance:manager', 'POST:/deposit-channel/remove/{channelId}',
     '/deposit-channel/remove/{channelId}'),
    ('finance:manager', 'POST:/withdrawal-bank/remove/{id}',
     '/withdrawal-bank/remove/{id}');

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 1, UTC_TIMESTAMP(6), NULL, seed.permission_code, seed.permission_code,
       seed.target_identifier, 'POST', 0, 1
  FROM legacy_admin_inactive_permission_fixture seed
 WHERE NOT EXISTS (
       SELECT 1
         FROM az_permission permission
        WHERE permission.code = seed.permission_code
 );

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
  FROM legacy_admin_inactive_permission_fixture seed
  JOIN az_role role ON role.code = seed.role_code AND role.del = 0
  JOIN az_permission permission
    ON permission.code = seed.permission_code
   AND permission.del = 1;

DROP TEMPORARY TABLE IF EXISTS legacy_admin_inactive_menu_fixture;
CREATE TEMPORARY TABLE legacy_admin_inactive_menu_fixture (
    role_code varchar(255) NOT NULL,
    parent_name varchar(255) NOT NULL,
    menu_name varchar(255) NOT NULL,
    access_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO legacy_admin_inactive_menu_fixture (
    role_code, parent_name, menu_name, access_code
)
VALUES
    ('finance:manager', 'PaymentChannel', 'DepositChannelRemove',
     'finance:deposit-channel:remove'),
    ('finance:manager', 'PaymentBank', 'WithdrawalBankRemove',
     'finance:withdrawal-bank:remove');

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name,
    path, component, affix_tab, hide_in_menu, keep_alive, icon, `order`,
    title, built_in
)
SELECT 1, UTC_TIMESTAMP(6), NULL, parent.id, 'button', 1,
       seed.access_code, seed.menu_name, NULL, NULL, 0, 0, 0, NULL, 999,
       'menu.finance.remove', 1
  FROM legacy_admin_inactive_menu_fixture seed
  JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
 WHERE NOT EXISTS (
       SELECT 1 FROM az_menu menu WHERE menu.name = seed.menu_name
 );

INSERT INTO az_role_menu (
    del, create_time, update_time, role_id, menu_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
  FROM legacy_admin_inactive_menu_fixture seed
  JOIN az_role role ON role.code = seed.role_code AND role.del = 0
  JOIN az_menu menu ON menu.name = seed.menu_name AND menu.del = 1;

DROP TEMPORARY TABLE legacy_admin_inactive_menu_fixture;
DROP TEMPORARY TABLE legacy_admin_inactive_permission_fixture;
DROP TEMPORARY TABLE legacy_admin_role_menu_fixture;
DROP TEMPORARY TABLE legacy_admin_role_permission_fixture;
DROP TEMPORARY TABLE legacy_admin_role_fixture;
