-- Exact built-in Role catalog for current-schema initialization.
-- Roles are module-level, independently usable, and maintained as exact allowlists.
-- Active legacy Roles require the one-time migration and make this script fail closed.

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS admin_capability_role_seed;
CREATE TEMPORARY TABLE admin_capability_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    name varchar(255) NOT NULL,
    remark varchar(500) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_role_seed (code, name, remark)
VALUES
    ('admin', 'Admin 基础访问', 'Admin User 基础访问'),
    ('cash-bonus:manage', '现金奖励活动管理', '现金奖励活动管理能力'),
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
    ('compute-wallet:record:view', '算力钱包记录查看', '算力钱包记录查看能力'),
    ('compute-wallet:setting:manage', '算力钱包规则管理', '算力钱包规则管理能力'),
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
    ('lottery:manage', '抽奖管理', '抽奖管理能力'),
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
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/estimate'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/participants/detail/{customerId}'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/participants/export'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/participants/friends/page'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/participants/page'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/rewards/export'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/rewards/page'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/settings'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/settings/update'),
    ('cash-bonus:manage', 'POST:/cash-bonus-admin/statistics'),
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
    ('compute-wallet:record:view', 'POST:/compute-wallet-admin/page'),
    ('compute-wallet:setting:manage', 'POST:/compute-wallet-admin/settings'),
    ('compute-wallet:setting:manage', 'POST:/compute-wallet-admin/settings/update'),
    ('customer', 'POST:/compute-wallet/summary'),
    ('customer', 'POST:/compute-wallet/store'),
    ('customer', 'POST:/compute-wallet/take-out'),
    ('customer', 'POST:/compute-wallet/records'),
    ('customer:account:manage', 'GET:/customer/info/{id}'),
    ('customer:account:manage', 'POST:/customer/page'),
    ('customer:account:manage', 'POST:/customer/agent/update'),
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
    ('customer', 'POST:/cash-bonus/claim'),
    ('customer', 'POST:/cash-bonus/friends/page'),
    ('customer', 'POST:/cash-bonus/join'),
    ('customer', 'POST:/cash-bonus/progress'),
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
    ('customer', 'POST:/lottery/my-entry/page'),
    ('customer', 'POST:/market/ledger/page'),
    ('customer', 'POST:/market/order/page'),
    ('customer', 'POST:/market/order/purchase'),
    ('customer', 'POST:/market/order/transfer-out'),
    ('customer', 'POST:/market/product/complete-work'),
    ('customer', 'POST:/market/product/summary'),
    ('customer', 'POST:/market/work/config'),
    ('customer', 'POST:/payment-bank/enabled/page'),
    ('customer', 'POST:/referral-level/rates'),
    ('customer', 'POST:/referral-tier/rules'),
    ('customer', 'POST:/team-customer/overview'),
    ('customer', 'POST:/team-customer/page'),
    ('customer', 'POST:/vip-level/progress'),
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
    ('finance:payment-bank:manage', 'POST:/payment-bank/synchronize'),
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
    ('lottery:manage', 'POST:/lottery-admin/page'),
    ('lottery:manage', 'POST:/lottery-admin/info/{id}'),
    ('lottery:manage', 'POST:/lottery-admin/create'),
    ('lottery:manage', 'POST:/lottery-admin/update/{id}'),
    ('lottery:manage', 'POST:/lottery-admin/enable/{id}'),
    ('lottery:manage', 'POST:/lottery-admin/disable/{id}'),
    ('lottery:manage', 'POST:/lottery-admin/winners/{id}'),
    ('lottery:manage', 'POST:/lottery-admin/participants/{id}'),
    ('lottery:manage', 'POST:/lottery-admin/numbers/{id}'),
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
    ('setting:customer-operations:manage', 'POST:/setting/vip-level'),
    ('setting:customer-operations:manage', 'POST:/setting/vip-level/update'),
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
    ('cash-bonus:manage', 'CashBonus'),
    ('cash-bonus:manage', 'CashBonusParticipants'),
    ('cash-bonus:manage', 'CashBonusParticipantsDetail'),
    ('cash-bonus:manage', 'CashBonusParticipantsExport'),
    ('cash-bonus:manage', 'CashBonusRewards'),
    ('cash-bonus:manage', 'CashBonusRewardsExport'),
    ('cash-bonus:manage', 'CashBonusSettings'),
    ('cash-bonus:manage', 'CashBonusSettingsEstimate'),
    ('cash-bonus:manage', 'CashBonusSettingsUpdate'),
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
    ('compute-wallet:record:view', 'ComputeWallet'),
    ('compute-wallet:record:view', 'ComputeWalletRecords'),
    ('compute-wallet:setting:manage', 'ComputeWallet'),
    ('compute-wallet:setting:manage', 'ComputeWalletSetting'),
    ('compute-wallet:setting:manage', 'ComputeWalletSettingUpdate'),
    ('customer:account:manage', 'Customer'),
    ('customer:account:manage', 'CustomerList'),
    ('customer:account:manage', 'CustomerTeamMembers'),
    ('customer:account:manage', 'CustomerUpdateAgent'),
    ('customer:account:manage', 'CustomerReplacePassword'),
    ('customer:account:manage', 'CustomerResetPaymentPassword'),
    ('customer:account:manage', 'CustomerUpdateRealCustomer'),
    ('customer:account:manage', 'CustomerUpdateStatus'),
    ('customer:balance-and-earning:manage', 'Customer'),
    ('customer:balance-and-earning:manage', 'CustomerBalanceAdd'),
    ('customer:balance-and-earning:manage', 'CustomerBalanceDeduct'),
    ('customer:balance-and-earning:manage', 'CustomerDailyEarningRate'),
    ('customer:balance-and-earning:manage', 'CustomerList'),
    ('customer:balance-and-earning:manage', 'CustomerTeamMembers'),
    ('customer:referral:manage', 'Customer'),
    ('customer:referral:manage', 'CustomerList'),
    ('customer:referral:manage', 'CustomerTeamMembers'),
    ('customer:referral:manage', 'CustomerReferralTierAutomatic'),
    ('customer:referral:manage', 'CustomerReferralTierUpdate'),
    ('customer:withdrawal-account:manage', 'Customer'),
    ('customer:withdrawal-account:manage', 'CustomerList'),
    ('customer:withdrawal-account:manage', 'CustomerTeamMembers'),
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
    ('finance:payment-bank:manage', 'PaymentBankSynchronize'),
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
    ('lottery:manage', 'Lottery'),
    ('lottery:manage', 'LotteryRound'),
    ('lottery:manage', 'LotteryCreate'),
    ('lottery:manage', 'LotteryUpdate'),
    ('lottery:manage', 'LotteryWinners'),
    ('lottery:manage', 'LotteryEnable'),
    ('lottery:manage', 'LotteryDisable'),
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
    ('setting:customer-operations:manage', 'VipLevelSetting'),
    ('setting:customer-operations:manage', 'VipLevelSettingUpdate'),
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

DROP TEMPORARY TABLE IF EXISTS admin_capability_legacy_role_seed;
CREATE TEMPORARY TABLE admin_capability_legacy_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_legacy_role_seed (code)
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

DROP TEMPORARY TABLE IF EXISTS admin_capability_unexpected_built_in_role;
CREATE TEMPORARY TABLE admin_capability_unexpected_built_in_role (
    code varchar(255) NOT NULL PRIMARY KEY
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_unexpected_built_in_role (code)
SELECT role.code
  FROM az_role role
  LEFT JOIN admin_capability_role_seed seed ON seed.code = role.code
 WHERE role.del = 0
   AND role.built_in = 1
   AND seed.code IS NULL;

DROP TEMPORARY TABLE IF EXISTS admin_capability_role_gate;
CREATE TEMPORARY TABLE admin_capability_role_gate (
    check_value tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_role_gate (check_value)
SELECT CASE
           WHEN (SELECT COUNT(*) FROM admin_capability_role_seed) = 34
            AND NOT EXISTS (
                SELECT 1
                  FROM admin_capability_role_permission_seed seed
                  LEFT JOIN az_permission permission
                    ON permission.code = seed.permission_code
                   AND permission.del = 0
                 WHERE permission.id IS NULL
            )
            AND NOT EXISTS (
                SELECT 1
                  FROM admin_capability_role_menu_seed seed
                  LEFT JOIN az_menu menu
                    ON menu.name = seed.menu_name
                   AND menu.del = 0
                 WHERE menu.id IS NULL
            )
            AND NOT EXISTS (
                SELECT 1
                  FROM az_role role
                  JOIN admin_capability_legacy_role_seed legacy
                    ON legacy.code = role.code
                 WHERE role.del = 0
            )
            AND NOT EXISTS (
                SELECT 1 FROM admin_capability_unexpected_built_in_role
            )
           THEN 1
           ELSE NULL
       END;

SET @admin_capability_bootstrap_default_admin := (
    SELECT CASE
               WHEN EXISTS (
                    SELECT 1
                      FROM sys_admin admin
                      JOIN az_user rbac_user
                        ON rbac_user.id = admin.user_id
                       AND rbac_user.del = 0
                     WHERE admin.username = 'admin'
                       AND admin.del = 0
               )
                AND EXISTS (
                    SELECT 1
                      FROM sys_admin admin
                      JOIN az_user_role binding
                        ON binding.user_id = admin.user_id
                       AND binding.del = 0
                      JOIN az_role role
                        ON role.id = binding.role_id
                       AND role.code = 'admin'
                       AND role.del = 0
                     WHERE admin.username = 'admin'
                       AND admin.del = 0
               )
                AND NOT EXISTS (
                    SELECT 1
                      FROM sys_admin admin
                      JOIN az_user_role binding
                        ON binding.user_id = admin.user_id
                       AND binding.del = 0
                      JOIN az_role role
                        ON role.id = binding.role_id
                       AND role.del = 0
                     WHERE admin.del = 0
                       AND role.code <> 'admin'
               )
                AND NOT EXISTS (
                    SELECT 1
                      FROM sys_admin admin
                      JOIN az_user_role binding
                        ON binding.user_id = admin.user_id
                      JOIN az_role role
                        ON role.id = binding.role_id
                      JOIN admin_capability_role_seed seed
                        ON seed.code = role.code
                       AND seed.code NOT IN ('admin', 'customer')
                     WHERE admin.username = 'admin'
               )
               THEN 1
               ELSE 0
           END
);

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

INSERT INTO az_user_role (
    del, create_time, update_time, user_id, role_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
  FROM sys_admin admin
  CROSS JOIN admin_capability_role_seed seed
  JOIN az_role role
    ON role.code = seed.code
   AND role.del = 0
 WHERE @admin_capability_bootstrap_default_admin = 1
   AND admin.username = 'admin'
   AND admin.del = 0
   AND seed.code NOT IN ('admin', 'customer')
   AND NOT EXISTS (
       SELECT 1
         FROM az_user_role binding
        WHERE binding.user_id = admin.user_id
          AND binding.role_id = role.id
          AND binding.del = 0
   );

DROP TEMPORARY TABLE admin_capability_legacy_role_seed;
DROP TEMPORARY TABLE admin_capability_unexpected_built_in_role;
DROP TEMPORARY TABLE admin_capability_role_gate;
DROP TEMPORARY TABLE admin_capability_role_menu_seed;
DROP TEMPORARY TABLE admin_capability_role_permission_seed;
DROP TEMPORARY TABLE admin_capability_role_seed;
