-- One-time Admin capability Role migration.
-- Baseline: ec6156dd58bc95a1221231270b4c68e3c4c4646a.
-- Execute exactly once in one MySQL session while application writes are stopped.
-- This migration maps every holder by legacy Role code and never reads usernames.
-- The executor needs CREATE ROUTINE privileges; the rollback wrapper procedure is removed before the final gate.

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
    ('customer', '客户基础访问', 'Customer 基础访问'),
    ('rbac:manager', 'RBAC 管理', '维护后台用户、角色、权限和菜单'),
    ('i18n:manager', '国际化配置管理', '维护动态国际化配置'),
    ('image:manager', '托管图片管理', '查看和删除托管图片'),
    ('statistics:viewer', '运营统计查看', '查看运营统计数据'),
    ('customer-ledger:viewer', '客户账本查看', '查看客户余额账本'),
    ('setting:reg:view', '注册设置查看', '注册设置查看能力'),
    ('setting:reg:update', '注册设置修改', '注册设置修改能力'),
    ('setting:payment:view', '支付设置查看', '支付设置查看能力'),
    ('setting:payment:update', '支付设置修改', '支付设置修改能力'),
    ('setting:withdrawal:view', '提现设置查看', '提现设置查看能力'),
    ('setting:withdrawal:update', '提现设置修改', '提现设置修改能力'),
    ('setting:work:view', '工作计划查看', '工作计划查看能力'),
    ('setting:work:update', '工作计划修改', '工作计划修改能力'),
    ('setting:referral-level:view', '推荐层级设置查看', '推荐层级设置查看能力'),
    ('setting:referral-level:update', '推荐层级设置修改', '推荐层级设置修改能力'),
    ('setting:referral-tier:view', '推荐等级设置查看', '推荐等级设置查看能力'),
    ('setting:referral-tier:update', '推荐等级设置修改', '推荐等级设置修改能力'),
    ('setting:customer-support:view', '客户支持设置查看', '客户支持设置查看能力'),
    ('setting:customer-support:update', '客户支持设置修改', '客户支持设置修改能力'),
    ('setting:log:view', '设置日志查看', '设置日志查看能力'),
    ('customer:view', '客户查看', '客户查看能力'),
    ('customer:password:replace', '客户登录密码替换', '客户登录密码替换能力'),
    ('customer:payment-password:reset', '客户支付密码重置', '客户支付密码重置能力'),
    ('customer:status:update', '客户状态修改', '客户状态修改能力'),
    ('customer:real-customer:update', '真实客户分类修改', '真实客户分类修改能力'),
    ('customer:balance:add', '客户余额增加', '客户余额增加能力'),
    ('customer:balance:deduct', '客户余额扣减', '客户余额扣减能力'),
    ('customer:referral-tier:update', '客户推荐等级修改', '客户推荐等级修改能力'),
    ('customer:referral-tier:automatic', '客户推荐等级自动升级启用', '客户推荐等级自动升级启用能力'),
    ('customer:daily-earning-rate:update', '客户收益率修改', '客户收益率修改能力'),
    ('customer:withdrawal-account:manage', '客户提现账户管理', '客户提现账户管理能力'),
    ('finance:payment-channel:view', '支付通道查看及余额查询', '支付通道查看及余额查询能力'),
    ('finance:payment-channel:create', '支付通道创建', '支付通道创建能力'),
    ('finance:payment-channel:update', '支付通道修改', '支付通道修改能力'),
    ('finance:payment-bank:view', '支付银行查看', '支付银行查看能力'),
    ('finance:payment-bank:create', '支付银行创建', '支付银行创建能力'),
    ('finance:payment-bank:update', '支付银行修改', '支付银行修改能力'),
    ('finance:payment-bank:import', '支付银行导入', '支付银行导入能力'),
    ('finance:deposit-amount:view', '充值金额查看', '充值金额查看能力'),
    ('finance:deposit-amount:create', '充值金额创建', '充值金额创建能力'),
    ('finance:deposit-amount:update', '充值金额修改', '充值金额修改能力'),
    ('finance:deposit-amount:remove', '充值金额删除', '充值金额删除能力'),
    ('finance:withdrawal-amount:view', '提现金额查看', '提现金额查看能力'),
    ('finance:withdrawal-amount:create', '提现金额创建', '提现金额创建能力'),
    ('finance:withdrawal-amount:update', '提现金额修改', '提现金额修改能力'),
    ('finance:withdrawal-amount:remove', '提现金额删除', '提现金额删除能力'),
    ('finance:deposit:view', '客户充值查看', '客户充值查看能力'),
    ('finance:deposit:evidence:view', '客户充值诊断查看', '客户充值诊断查看能力'),
    ('finance:deposit:complete', '客户充值完成', '客户充值完成能力'),
    ('finance:withdrawal:view', '客户提现查看', '客户提现查看能力'),
    ('finance:withdrawal:evidence:view', '客户提现诊断查看', '客户提现诊断查看能力'),
    ('finance:withdrawal:approve', '客户提现批准', '客户提现批准能力'),
    ('finance:withdrawal:reject', '客户提现驳回', '客户提现驳回能力'),
    ('finance:withdrawal:transfer', '客户提现转账', '客户提现转账能力'),
    ('finance:withdrawal:transfer-acknowledged', '提现转账已受理确认', '提现转账已受理确认能力'),
    ('finance:withdrawal:transfer-succeeded', '提现转账成功确认', '提现转账成功确认能力'),
    ('finance:withdrawal:transfer-failed', '提现转账失败确认', '提现转账失败确认能力'),
    ('finance:withdrawal:recipient', '提现收款信息修改', '提现收款信息修改能力'),
    ('finance:withdrawal:terminate', '提现转账终止', '提现转账终止能力'),
    ('finance:withdrawal:remark', '提现备注修改', '提现备注修改能力'),
    ('finance:payment-transaction:view', '支付交易诊断查看', '支付交易诊断查看能力'),
    ('content:banner:view', 'Banner 查看', 'Banner 查看能力'),
    ('content:news:view', 'News 查看', 'News 查看能力'),
    ('content:announcement:view', 'Announcement 查看', 'Announcement 查看能力'),
    ('content:banner:create', 'Banner 创建', 'Banner 创建能力'),
    ('content:banner:update', 'Banner 修改', 'Banner 修改能力'),
    ('content:banner:enable', 'Banner 启用', 'Banner 启用能力'),
    ('content:banner:disable', 'Banner 禁用', 'Banner 禁用能力'),
    ('content:banner:remove', 'Banner 删除', 'Banner 删除能力'),
    ('content:news:create', 'News 创建', 'News 创建能力'),
    ('content:news:update', 'News 修改', 'News 修改能力'),
    ('content:news:enable', 'News 启用', 'News 启用能力'),
    ('content:news:disable', 'News 禁用', 'News 禁用能力'),
    ('content:news:view-count', 'News 浏览量修改', 'News 浏览量修改能力'),
    ('content:news:remove', 'News 删除', 'News 删除能力'),
    ('content:announcement:create', 'Announcement 创建', 'Announcement 创建能力'),
    ('content:announcement:update', 'Announcement 修改', 'Announcement 修改能力'),
    ('content:announcement:enable', 'Announcement 启用', 'Announcement 启用能力'),
    ('content:announcement:disable', 'Announcement 禁用', 'Announcement 禁用能力'),
    ('content:announcement:remove', 'Announcement 删除', 'Announcement 删除能力'),
    ('content:about-us:view', 'About Us 查看', 'About Us 查看能力'),
    ('content:about-us:update', 'About Us 修改', 'About Us 修改能力'),
    ('market:category:view', 'Product Category 查看', 'Product Category 查看能力'),
    ('market:category:create', 'Product Category 创建', 'Product Category 创建能力'),
    ('market:category:update', 'Product Category 修改', 'Product Category 修改能力'),
    ('market:category:remove', 'Product Category 删除', 'Product Category 删除能力'),
    ('market:product:view', 'Product 查看', 'Product 查看能力'),
    ('market:product:create', 'Product 创建', 'Product 创建能力'),
    ('market:product:update', 'Product 修改', 'Product 修改能力'),
    ('market:product:remove', 'Product 删除', 'Product 删除能力');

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
    ('i18n:manager', 'POST:/sys/i18n-message/categories'),
    ('i18n:manager', 'POST:/sys/i18n-message/create'),
    ('i18n:manager', 'POST:/sys/i18n-message/page'),
    ('i18n:manager', 'POST:/sys/i18n-message/remove/{messageKey}'),
    ('i18n:manager', 'POST:/sys/i18n-message/save'),
    ('i18n:manager', 'POST:/sys/i18n-message/values/{messageKey}'),
    ('image:manager', 'POST:/image/page'),
    ('image:manager', 'POST:/image/remove/{id}'),
    ('statistics:viewer', 'POST:/statistics/overview'),
    ('statistics:viewer', 'POST:/statistics/range'),
    ('customer-ledger:viewer', 'POST:/customer-ledger-admin/page'),
    ('setting:reg:view', 'POST:/setting/reg'),
    ('setting:reg:update', 'POST:/setting/reg'),
    ('setting:reg:update', 'POST:/setting/reg/update'),
    ('setting:payment:view', 'POST:/setting/payment'),
    ('setting:payment:update', 'POST:/setting/payment'),
    ('setting:payment:update', 'POST:/setting/payment/update'),
    ('setting:withdrawal:view', 'POST:/setting/withdrawal'),
    ('setting:withdrawal:update', 'POST:/setting/withdrawal'),
    ('setting:withdrawal:update', 'POST:/setting/withdrawal/update'),
    ('setting:work:view', 'POST:/setting/work'),
    ('setting:work:update', 'POST:/setting/work'),
    ('setting:work:update', 'POST:/setting/work/update'),
    ('setting:referral-level:view', 'POST:/setting/referral-level'),
    ('setting:referral-level:update', 'POST:/setting/referral-level'),
    ('setting:referral-level:update', 'POST:/setting/referral-level/update'),
    ('setting:referral-tier:view', 'POST:/referral-tier/rules'),
    ('setting:referral-tier:update', 'POST:/referral-tier/rules'),
    ('setting:referral-tier:update', 'POST:/referral-tier/update'),
    ('setting:customer-support:view', 'POST:/setting/customer-support/query'),
    ('setting:customer-support:update', 'POST:/setting/customer-support/query'),
    ('setting:customer-support:update', 'POST:/setting/customer-support/update'),
    ('setting:log:view', 'POST:/setting/log/page'),
    ('customer:view', 'GET:/customer/info/{id}'),
    ('customer:view', 'POST:/customer/page'),
    ('customer:view', 'POST:/customer/team/page'),
    ('customer:password:replace', 'GET:/customer/info/{id}'),
    ('customer:password:replace', 'POST:/customer/page'),
    ('customer:password:replace', 'POST:/customer/password/replace'),
    ('customer:password:replace', 'POST:/customer/team/page'),
    ('customer:payment-password:reset', 'GET:/customer/info/{id}'),
    ('customer:payment-password:reset', 'POST:/customer/page'),
    ('customer:payment-password:reset', 'POST:/customer/payment-password/reset'),
    ('customer:payment-password:reset', 'POST:/customer/team/page'),
    ('customer:status:update', 'GET:/customer/info/{id}'),
    ('customer:status:update', 'POST:/customer/page'),
    ('customer:status:update', 'POST:/customer/status/update'),
    ('customer:status:update', 'POST:/customer/team/page'),
    ('customer:real-customer:update', 'GET:/customer/info/{id}'),
    ('customer:real-customer:update', 'POST:/customer/page'),
    ('customer:real-customer:update', 'POST:/customer/real-customer/update'),
    ('customer:real-customer:update', 'POST:/customer/team/page'),
    ('customer:balance:add', 'GET:/customer/info/{id}'),
    ('customer:balance:add', 'POST:/customer/balance/add'),
    ('customer:balance:add', 'POST:/customer/page'),
    ('customer:balance:add', 'POST:/customer/team/page'),
    ('customer:balance:deduct', 'GET:/customer/info/{id}'),
    ('customer:balance:deduct', 'POST:/customer/balance/deduct'),
    ('customer:balance:deduct', 'POST:/customer/page'),
    ('customer:balance:deduct', 'POST:/customer/team/page'),
    ('customer:referral-tier:update', 'GET:/customer/info/{id}'),
    ('customer:referral-tier:update', 'POST:/customer-referral-tier/update/{customerId}'),
    ('customer:referral-tier:update', 'POST:/customer/page'),
    ('customer:referral-tier:update', 'POST:/customer/team/page'),
    ('customer:referral-tier:automatic', 'GET:/customer/info/{id}'),
    ('customer:referral-tier:automatic', 'POST:/customer-referral-tier/automatic/{customerId}'),
    ('customer:referral-tier:automatic', 'POST:/customer/page'),
    ('customer:referral-tier:automatic', 'POST:/customer/team/page'),
    ('customer:daily-earning-rate:update', 'GET:/customer/info/{id}'),
    ('customer:daily-earning-rate:update', 'POST:/customer/daily-earning-rate/update'),
    ('customer:daily-earning-rate:update', 'POST:/customer/page'),
    ('customer:daily-earning-rate:update', 'POST:/customer/team/page'),
    ('customer:withdrawal-account:manage', 'GET:/customer/info/{id}'),
    ('customer:withdrawal-account:manage', 'POST:/customer/page'),
    ('customer:withdrawal-account:manage', 'POST:/customer/team/page'),
    ('customer:withdrawal-account:manage', 'POST:/customer/withdrawal-account/save'),
    ('customer:withdrawal-account:manage', 'POST:/customer/withdrawal-account/{customerId}'),
    ('customer:withdrawal-account:manage', 'POST:/payment-bank/list'),
    ('finance:payment-channel:view', 'POST:/payment-channel/info/{id}'),
    ('finance:payment-channel:view', 'POST:/payment-channel/list'),
    ('finance:payment-channel:view', 'POST:/payment-channel/query-mch-balance/{id}'),
    ('finance:payment-channel:create', 'POST:/payment-channel/create'),
    ('finance:payment-channel:create', 'POST:/payment-channel/info/{id}'),
    ('finance:payment-channel:create', 'POST:/payment-channel/list'),
    ('finance:payment-channel:create', 'POST:/payment-channel/query-mch-balance/{id}'),
    ('finance:payment-channel:update', 'POST:/payment-channel/info/{id}'),
    ('finance:payment-channel:update', 'POST:/payment-channel/list'),
    ('finance:payment-channel:update', 'POST:/payment-channel/query-mch-balance/{id}'),
    ('finance:payment-channel:update', 'POST:/payment-channel/update/{id}'),
    ('finance:payment-bank:view', 'POST:/payment-bank/list'),
    ('finance:payment-bank:view', 'POST:/payment-bank/page'),
    ('finance:payment-bank:create', 'POST:/payment-bank/create'),
    ('finance:payment-bank:create', 'POST:/payment-bank/list'),
    ('finance:payment-bank:create', 'POST:/payment-bank/page'),
    ('finance:payment-bank:update', 'POST:/payment-bank/list'),
    ('finance:payment-bank:update', 'POST:/payment-bank/page'),
    ('finance:payment-bank:update', 'POST:/payment-bank/update/{id}'),
    ('finance:payment-bank:import', 'POST:/payment-bank/import'),
    ('finance:payment-bank:import', 'POST:/payment-bank/list'),
    ('finance:payment-bank:import', 'POST:/payment-bank/page'),
    ('finance:deposit-amount:view', 'POST:/deposit-amount-option/list'),
    ('finance:deposit-amount:create', 'POST:/deposit-amount-option/create'),
    ('finance:deposit-amount:create', 'POST:/deposit-amount-option/list'),
    ('finance:deposit-amount:update', 'POST:/deposit-amount-option/list'),
    ('finance:deposit-amount:update', 'POST:/deposit-amount-option/update/{optionId}'),
    ('finance:deposit-amount:remove', 'POST:/deposit-amount-option/list'),
    ('finance:deposit-amount:remove', 'POST:/deposit-amount-option/remove/{optionId}'),
    ('finance:withdrawal-amount:view', 'POST:/withdrawal-amount-option/list'),
    ('finance:withdrawal-amount:create', 'POST:/withdrawal-amount-option/create'),
    ('finance:withdrawal-amount:create', 'POST:/withdrawal-amount-option/list'),
    ('finance:withdrawal-amount:update', 'POST:/withdrawal-amount-option/list'),
    ('finance:withdrawal-amount:update', 'POST:/withdrawal-amount-option/update/{optionId}'),
    ('finance:withdrawal-amount:remove', 'POST:/withdrawal-amount-option/list'),
    ('finance:withdrawal-amount:remove', 'POST:/withdrawal-amount-option/remove/{optionId}'),
    ('finance:deposit:view', 'POST:/deposit-admin/info/{transactionNo}'),
    ('finance:deposit:view', 'POST:/deposit-admin/page'),
    ('finance:deposit:view', 'POST:/payment-channel/list'),
    ('finance:deposit:evidence:view', 'POST:/deposit-admin/info/{transactionNo}'),
    ('finance:deposit:evidence:view', 'POST:/deposit-admin/page'),
    ('finance:deposit:evidence:view', 'POST:/payment-channel/list'),
    ('finance:deposit:evidence:view', 'POST:/payment-transaction/data/{id}'),
    ('finance:deposit:evidence:view', 'POST:/provider-callback-log/page'),
    ('finance:deposit:evidence:view', 'POST:/provider-callback-log/payload/{id}'),
    ('finance:deposit:complete', 'POST:/deposit-admin/complete/{transactionNo}'),
    ('finance:deposit:complete', 'POST:/deposit-admin/info/{transactionNo}'),
    ('finance:deposit:complete', 'POST:/deposit-admin/page'),
    ('finance:deposit:complete', 'POST:/deposit-admin/query-order/{transactionNo}'),
    ('finance:deposit:complete', 'POST:/payment-channel/list'),
    ('finance:withdrawal:view', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:view', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:view', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:evidence:view', 'POST:/payment-transaction/data/{id}'),
    ('finance:withdrawal:evidence:view', 'POST:/provider-callback-log/page'),
    ('finance:withdrawal:evidence:view', 'POST:/provider-callback-log/payload/{id}'),
    ('finance:withdrawal:evidence:view', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:evidence:view', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:evidence:view', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:approve', 'POST:/withdrawal-admin/approve/{id}'),
    ('finance:withdrawal:approve', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:approve', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:approve', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:reject', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:reject', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:reject', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:reject', 'POST:/withdrawal-admin/reject/{id}'),
    ('finance:withdrawal:transfer', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:transfer', 'POST:/withdrawal-admin/initiate-transfer/{id}'),
    ('finance:withdrawal:transfer', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:transfer', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:transfer', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('finance:withdrawal:transfer', 'POST:/withdrawal-admin/retry-transfer/{id}'),
    ('finance:withdrawal:transfer', 'POST:/withdrawal-admin/transfer-channels/{id}'),
    ('finance:withdrawal:transfer-acknowledged', 'POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}'),
    ('finance:withdrawal:transfer-acknowledged', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:transfer-acknowledged', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:transfer-acknowledged', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:transfer-acknowledged', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('finance:withdrawal:transfer-succeeded', 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}'),
    ('finance:withdrawal:transfer-succeeded', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:transfer-succeeded', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:transfer-succeeded', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:transfer-succeeded', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('finance:withdrawal:transfer-failed', 'POST:/withdrawal-admin/confirm-transfer-failed/{id}'),
    ('finance:withdrawal:transfer-failed', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:transfer-failed', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:transfer-failed', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:transfer-failed', 'POST:/withdrawal-admin/query-transfer-order/{transactionNo}'),
    ('finance:withdrawal:recipient', 'POST:/payment-bank/list'),
    ('finance:withdrawal:recipient', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:recipient', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:recipient', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:recipient', 'POST:/withdrawal-admin/recipient/{id}'),
    ('finance:withdrawal:terminate', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:terminate', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:terminate', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:terminate', 'POST:/withdrawal-admin/terminate-transfer/{id}'),
    ('finance:withdrawal:remark', 'POST:/withdrawal-admin/info/{id}'),
    ('finance:withdrawal:remark', 'POST:/withdrawal-admin/page'),
    ('finance:withdrawal:remark', 'POST:/withdrawal-admin/pending-count'),
    ('finance:withdrawal:remark', 'POST:/withdrawal-admin/remark/{id}'),
    ('finance:payment-transaction:view', 'POST:/payment-transaction/data/{id}'),
    ('finance:payment-transaction:view', 'POST:/payment-transaction/page'),
    ('finance:payment-transaction:view', 'POST:/provider-callback-log/page'),
    ('finance:payment-transaction:view', 'POST:/provider-callback-log/payload/{id}'),
    ('content:banner:view', 'POST:/banner/page'),
    ('content:news:view', 'POST:/news/page'),
    ('content:announcement:view', 'POST:/announcement/page'),
    ('content:banner:create', 'POST:/banner/create'),
    ('content:banner:create', 'POST:/banner/page'),
    ('content:banner:update', 'POST:/banner/page'),
    ('content:banner:update', 'POST:/banner/update/{id}'),
    ('content:banner:enable', 'POST:/banner/enable/{id}'),
    ('content:banner:enable', 'POST:/banner/page'),
    ('content:banner:disable', 'POST:/banner/disable/{id}'),
    ('content:banner:disable', 'POST:/banner/page'),
    ('content:banner:remove', 'POST:/banner/page'),
    ('content:banner:remove', 'POST:/banner/remove/{id}'),
    ('content:news:create', 'POST:/news/create'),
    ('content:news:create', 'POST:/news/page'),
    ('content:news:update', 'POST:/news/page'),
    ('content:news:update', 'POST:/news/update/{id}'),
    ('content:news:enable', 'POST:/news/enable/{id}'),
    ('content:news:enable', 'POST:/news/page'),
    ('content:news:disable', 'POST:/news/disable/{id}'),
    ('content:news:disable', 'POST:/news/page'),
    ('content:news:view-count', 'POST:/news/page'),
    ('content:news:view-count', 'POST:/news/view-count/{id}'),
    ('content:news:remove', 'POST:/news/page'),
    ('content:news:remove', 'POST:/news/remove/{id}'),
    ('content:announcement:create', 'POST:/announcement/create'),
    ('content:announcement:create', 'POST:/announcement/page'),
    ('content:announcement:create', 'POST:/announcement/recipient/search'),
    ('content:announcement:update', 'POST:/announcement/info/{id}'),
    ('content:announcement:update', 'POST:/announcement/page'),
    ('content:announcement:update', 'POST:/announcement/recipient/search'),
    ('content:announcement:update', 'POST:/announcement/update/{id}'),
    ('content:announcement:enable', 'POST:/announcement/enable/{id}'),
    ('content:announcement:enable', 'POST:/announcement/page'),
    ('content:announcement:disable', 'POST:/announcement/disable/{id}'),
    ('content:announcement:disable', 'POST:/announcement/page'),
    ('content:announcement:remove', 'POST:/announcement/page'),
    ('content:announcement:remove', 'POST:/announcement/remove/{id}'),
    ('content:about-us:view', 'POST:/about-us/info'),
    ('content:about-us:update', 'POST:/about-us/info'),
    ('content:about-us:update', 'POST:/about-us/update'),
    ('market:category:view', 'POST:/market/category/list'),
    ('market:category:create', 'POST:/market/category/create'),
    ('market:category:create', 'POST:/market/category/list'),
    ('market:category:update', 'POST:/market/category/list'),
    ('market:category:update', 'POST:/market/category/update'),
    ('market:category:remove', 'POST:/market/category/list'),
    ('market:category:remove', 'POST:/market/category/remove/{id}'),
    ('market:product:view', 'POST:/market/product/page'),
    ('market:product:create', 'POST:/market/category/list'),
    ('market:product:create', 'POST:/market/product/create'),
    ('market:product:create', 'POST:/market/product/page'),
    ('market:product:update', 'POST:/market/category/list'),
    ('market:product:update', 'POST:/market/product/page'),
    ('market:product:update', 'POST:/market/product/update'),
    ('market:product:remove', 'POST:/market/product/page'),
    ('market:product:remove', 'POST:/market/product/remove/{id}');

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
    ('i18n:manager', 'I18nMessage'),
    ('i18n:manager', 'I18nMessageRemove'),
    ('i18n:manager', 'I18nMessageSave'),
    ('i18n:manager', 'System'),
    ('image:manager', 'Image'),
    ('image:manager', 'ImageRemove'),
    ('image:manager', 'System'),
    ('customer-ledger:viewer', 'Finance'),
    ('customer-ledger:viewer', 'Ledger'),
    ('setting:reg:view', 'RegSetting'),
    ('setting:reg:view', 'System'),
    ('setting:reg:update', 'RegSetting'),
    ('setting:reg:update', 'RegSettingUpdate'),
    ('setting:reg:update', 'System'),
    ('setting:payment:view', 'PaymentSetting'),
    ('setting:payment:view', 'System'),
    ('setting:payment:update', 'PaymentSetting'),
    ('setting:payment:update', 'PaymentSettingUpdate'),
    ('setting:payment:update', 'System'),
    ('setting:withdrawal:view', 'System'),
    ('setting:withdrawal:view', 'WithdrawalSetting'),
    ('setting:withdrawal:update', 'System'),
    ('setting:withdrawal:update', 'WithdrawalSetting'),
    ('setting:withdrawal:update', 'WithdrawalSettingUpdate'),
    ('setting:work:view', 'System'),
    ('setting:work:view', 'WorkSetting'),
    ('setting:work:update', 'System'),
    ('setting:work:update', 'WorkSetting'),
    ('setting:work:update', 'WorkSettingUpdate'),
    ('setting:referral-level:view', 'ReferralLevelSetting'),
    ('setting:referral-level:view', 'System'),
    ('setting:referral-level:update', 'ReferralLevelSetting'),
    ('setting:referral-level:update', 'ReferralLevelSettingUpdate'),
    ('setting:referral-level:update', 'System'),
    ('setting:referral-tier:view', 'Finance'),
    ('setting:referral-tier:view', 'ReferralTier'),
    ('setting:referral-tier:update', 'Finance'),
    ('setting:referral-tier:update', 'ReferralTier'),
    ('setting:referral-tier:update', 'ReferralTierUpdate'),
    ('setting:customer-support:view', 'CustomerSupportSetting'),
    ('setting:customer-support:view', 'System'),
    ('setting:customer-support:update', 'CustomerSupportSetting'),
    ('setting:customer-support:update', 'CustomerSupportSettingUpdate'),
    ('setting:customer-support:update', 'System'),
    ('setting:log:view', 'SettingLog'),
    ('setting:log:view', 'System'),
    ('customer:view', 'Customer'),
    ('customer:view', 'CustomerList'),
    ('customer:password:replace', 'Customer'),
    ('customer:password:replace', 'CustomerList'),
    ('customer:password:replace', 'CustomerReplacePassword'),
    ('customer:payment-password:reset', 'Customer'),
    ('customer:payment-password:reset', 'CustomerList'),
    ('customer:payment-password:reset', 'CustomerResetPaymentPassword'),
    ('customer:status:update', 'Customer'),
    ('customer:status:update', 'CustomerList'),
    ('customer:status:update', 'CustomerUpdateStatus'),
    ('customer:real-customer:update', 'Customer'),
    ('customer:real-customer:update', 'CustomerList'),
    ('customer:real-customer:update', 'CustomerUpdateRealCustomer'),
    ('customer:balance:add', 'Customer'),
    ('customer:balance:add', 'CustomerBalanceAdd'),
    ('customer:balance:add', 'CustomerList'),
    ('customer:balance:deduct', 'Customer'),
    ('customer:balance:deduct', 'CustomerBalanceDeduct'),
    ('customer:balance:deduct', 'CustomerList'),
    ('customer:referral-tier:update', 'Customer'),
    ('customer:referral-tier:update', 'CustomerList'),
    ('customer:referral-tier:update', 'CustomerReferralTierUpdate'),
    ('customer:referral-tier:automatic', 'Customer'),
    ('customer:referral-tier:automatic', 'CustomerList'),
    ('customer:referral-tier:automatic', 'CustomerReferralTierAutomatic'),
    ('customer:daily-earning-rate:update', 'Customer'),
    ('customer:daily-earning-rate:update', 'CustomerDailyEarningRate'),
    ('customer:daily-earning-rate:update', 'CustomerList'),
    ('customer:withdrawal-account:manage', 'Customer'),
    ('customer:withdrawal-account:manage', 'CustomerList'),
    ('customer:withdrawal-account:manage', 'CustomerWithdrawalAccount'),
    ('finance:payment-channel:view', 'Finance'),
    ('finance:payment-channel:view', 'PaymentChannel'),
    ('finance:payment-channel:create', 'Finance'),
    ('finance:payment-channel:create', 'PaymentChannel'),
    ('finance:payment-channel:create', 'PaymentChannelCreate'),
    ('finance:payment-channel:update', 'Finance'),
    ('finance:payment-channel:update', 'PaymentChannel'),
    ('finance:payment-channel:update', 'PaymentChannelUpdate'),
    ('finance:payment-bank:view', 'Finance'),
    ('finance:payment-bank:view', 'PaymentBank'),
    ('finance:payment-bank:create', 'Finance'),
    ('finance:payment-bank:create', 'PaymentBank'),
    ('finance:payment-bank:create', 'PaymentBankCreate'),
    ('finance:payment-bank:update', 'Finance'),
    ('finance:payment-bank:update', 'PaymentBank'),
    ('finance:payment-bank:update', 'PaymentBankUpdate'),
    ('finance:payment-bank:import', 'Finance'),
    ('finance:payment-bank:import', 'PaymentBank'),
    ('finance:payment-bank:import', 'PaymentBankImport'),
    ('finance:deposit-amount:view', 'DepositAmount'),
    ('finance:deposit-amount:view', 'Finance'),
    ('finance:deposit-amount:create', 'DepositAmount'),
    ('finance:deposit-amount:create', 'DepositAmountCreate'),
    ('finance:deposit-amount:create', 'Finance'),
    ('finance:deposit-amount:update', 'DepositAmount'),
    ('finance:deposit-amount:update', 'DepositAmountUpdate'),
    ('finance:deposit-amount:update', 'Finance'),
    ('finance:deposit-amount:remove', 'DepositAmount'),
    ('finance:deposit-amount:remove', 'DepositAmountRemove'),
    ('finance:deposit-amount:remove', 'Finance'),
    ('finance:withdrawal-amount:view', 'Finance'),
    ('finance:withdrawal-amount:view', 'WithdrawalAmount'),
    ('finance:withdrawal-amount:create', 'Finance'),
    ('finance:withdrawal-amount:create', 'WithdrawalAmount'),
    ('finance:withdrawal-amount:create', 'WithdrawalAmountCreate'),
    ('finance:withdrawal-amount:update', 'Finance'),
    ('finance:withdrawal-amount:update', 'WithdrawalAmount'),
    ('finance:withdrawal-amount:update', 'WithdrawalAmountUpdate'),
    ('finance:withdrawal-amount:remove', 'Finance'),
    ('finance:withdrawal-amount:remove', 'WithdrawalAmount'),
    ('finance:withdrawal-amount:remove', 'WithdrawalAmountRemove'),
    ('finance:deposit:view', 'Customer'),
    ('finance:deposit:view', 'Deposit'),
    ('finance:deposit:evidence:view', 'Customer'),
    ('finance:deposit:evidence:view', 'Deposit'),
    ('finance:deposit:evidence:view', 'PaymentTransactionData'),
    ('finance:deposit:evidence:view', 'ProviderCallbackLog'),
    ('finance:deposit:evidence:view', 'ProviderCallbackPayload'),
    ('finance:deposit:complete', 'Customer'),
    ('finance:deposit:complete', 'Deposit'),
    ('finance:deposit:complete', 'DepositComplete'),
    ('finance:withdrawal:view', 'Customer'),
    ('finance:withdrawal:view', 'Withdrawal'),
    ('finance:withdrawal:evidence:view', 'Customer'),
    ('finance:withdrawal:evidence:view', 'PaymentTransactionData'),
    ('finance:withdrawal:evidence:view', 'ProviderCallbackLog'),
    ('finance:withdrawal:evidence:view', 'ProviderCallbackPayload'),
    ('finance:withdrawal:evidence:view', 'Withdrawal'),
    ('finance:withdrawal:approve', 'Customer'),
    ('finance:withdrawal:approve', 'Withdrawal'),
    ('finance:withdrawal:approve', 'WithdrawalApprove'),
    ('finance:withdrawal:reject', 'Customer'),
    ('finance:withdrawal:reject', 'Withdrawal'),
    ('finance:withdrawal:reject', 'WithdrawalReject'),
    ('finance:withdrawal:transfer', 'Customer'),
    ('finance:withdrawal:transfer', 'Withdrawal'),
    ('finance:withdrawal:transfer', 'WithdrawalTransfer'),
    ('finance:withdrawal:transfer-acknowledged', 'Customer'),
    ('finance:withdrawal:transfer-acknowledged', 'Withdrawal'),
    ('finance:withdrawal:transfer-acknowledged', 'WithdrawalTransferAcknowledged'),
    ('finance:withdrawal:transfer-succeeded', 'Customer'),
    ('finance:withdrawal:transfer-succeeded', 'Withdrawal'),
    ('finance:withdrawal:transfer-succeeded', 'WithdrawalTransferSucceeded'),
    ('finance:withdrawal:transfer-failed', 'Customer'),
    ('finance:withdrawal:transfer-failed', 'Withdrawal'),
    ('finance:withdrawal:transfer-failed', 'WithdrawalTransferFailed'),
    ('finance:withdrawal:recipient', 'Customer'),
    ('finance:withdrawal:recipient', 'Withdrawal'),
    ('finance:withdrawal:recipient', 'WithdrawalRecipient'),
    ('finance:withdrawal:terminate', 'Customer'),
    ('finance:withdrawal:terminate', 'Withdrawal'),
    ('finance:withdrawal:terminate', 'WithdrawalTerminate'),
    ('finance:withdrawal:remark', 'Customer'),
    ('finance:withdrawal:remark', 'Withdrawal'),
    ('finance:withdrawal:remark', 'WithdrawalRemark'),
    ('finance:payment-transaction:view', 'Customer'),
    ('finance:payment-transaction:view', 'Finance'),
    ('finance:payment-transaction:view', 'PaymentTransaction'),
    ('finance:payment-transaction:view', 'PaymentTransactionData'),
    ('finance:payment-transaction:view', 'ProviderCallbackLog'),
    ('finance:payment-transaction:view', 'ProviderCallbackPayload'),
    ('content:banner:view', 'Banner'),
    ('content:banner:view', 'Content'),
    ('content:news:view', 'Content'),
    ('content:news:view', 'News'),
    ('content:announcement:view', 'Announcement'),
    ('content:announcement:view', 'Content'),
    ('content:banner:create', 'Banner'),
    ('content:banner:create', 'BannerCreate'),
    ('content:banner:create', 'Content'),
    ('content:banner:update', 'Banner'),
    ('content:banner:update', 'BannerUpdate'),
    ('content:banner:update', 'Content'),
    ('content:banner:enable', 'Banner'),
    ('content:banner:enable', 'BannerEnable'),
    ('content:banner:enable', 'Content'),
    ('content:banner:disable', 'Banner'),
    ('content:banner:disable', 'BannerDisable'),
    ('content:banner:disable', 'Content'),
    ('content:banner:remove', 'Banner'),
    ('content:banner:remove', 'BannerRemove'),
    ('content:banner:remove', 'Content'),
    ('content:news:create', 'Content'),
    ('content:news:create', 'News'),
    ('content:news:create', 'NewsCreate'),
    ('content:news:update', 'Content'),
    ('content:news:update', 'News'),
    ('content:news:update', 'NewsUpdate'),
    ('content:news:enable', 'Content'),
    ('content:news:enable', 'News'),
    ('content:news:enable', 'NewsEnable'),
    ('content:news:disable', 'Content'),
    ('content:news:disable', 'News'),
    ('content:news:disable', 'NewsDisable'),
    ('content:news:view-count', 'Content'),
    ('content:news:view-count', 'News'),
    ('content:news:view-count', 'NewsViewCount'),
    ('content:news:remove', 'Content'),
    ('content:news:remove', 'News'),
    ('content:news:remove', 'NewsRemove'),
    ('content:announcement:create', 'Announcement'),
    ('content:announcement:create', 'AnnouncementCreate'),
    ('content:announcement:create', 'Content'),
    ('content:announcement:update', 'Announcement'),
    ('content:announcement:update', 'AnnouncementUpdate'),
    ('content:announcement:update', 'Content'),
    ('content:announcement:enable', 'Announcement'),
    ('content:announcement:enable', 'AnnouncementEnable'),
    ('content:announcement:enable', 'Content'),
    ('content:announcement:disable', 'Announcement'),
    ('content:announcement:disable', 'AnnouncementDisable'),
    ('content:announcement:disable', 'Content'),
    ('content:announcement:remove', 'Announcement'),
    ('content:announcement:remove', 'AnnouncementRemove'),
    ('content:announcement:remove', 'Content'),
    ('content:about-us:view', 'AboutUs'),
    ('content:about-us:view', 'Content'),
    ('content:about-us:update', 'AboutUs'),
    ('content:about-us:update', 'AboutUsUpdate'),
    ('content:about-us:update', 'Content'),
    ('market:category:view', 'MarketManagement'),
    ('market:category:view', 'ProductCategory'),
    ('market:category:create', 'MarketManagement'),
    ('market:category:create', 'ProductCategory'),
    ('market:category:create', 'ProductCategoryCreate'),
    ('market:category:update', 'MarketManagement'),
    ('market:category:update', 'ProductCategory'),
    ('market:category:update', 'ProductCategoryUpdate'),
    ('market:category:remove', 'MarketManagement'),
    ('market:category:remove', 'ProductCategory'),
    ('market:category:remove', 'ProductCategoryRemove'),
    ('market:product:view', 'MarketManagement'),
    ('market:product:view', 'Product'),
    ('market:product:create', 'MarketManagement'),
    ('market:product:create', 'Product'),
    ('market:product:create', 'ProductCreate'),
    ('market:product:update', 'MarketManagement'),
    ('market:product:update', 'Product'),
    ('market:product:update', 'ProductUpdate'),
    ('market:product:remove', 'MarketManagement'),
    ('market:product:remove', 'Product'),
    ('market:product:remove', 'ProductRemove');


DROP TEMPORARY TABLE IF EXISTS admin_capability_legacy_role_map;
CREATE TEMPORARY TABLE admin_capability_legacy_role_map (
    legacy_role_code varchar(255) NOT NULL,
    capability_role_code varchar(255) NOT NULL,
    PRIMARY KEY (legacy_role_code, capability_role_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_legacy_role_map (
    legacy_role_code, capability_role_code
)
VALUES
    ('setting:manager', 'setting:reg:view'),
    ('setting:manager', 'setting:reg:update'),
    ('setting:manager', 'setting:payment:view'),
    ('setting:manager', 'setting:payment:update'),
    ('setting:manager', 'setting:withdrawal:view'),
    ('setting:manager', 'setting:withdrawal:update'),
    ('setting:manager', 'setting:referral-level:view'),
    ('setting:manager', 'setting:referral-level:update'),
    ('setting:manager', 'setting:referral-tier:view'),
    ('setting:manager', 'setting:referral-tier:update'),
    ('setting:manager', 'setting:log:view'),
    ('business-setting:manager', 'setting:reg:view'),
    ('business-setting:manager', 'setting:reg:update'),
    ('business-setting:manager', 'setting:payment:view'),
    ('business-setting:manager', 'setting:payment:update'),
    ('business-setting:manager', 'setting:withdrawal:view'),
    ('business-setting:manager', 'setting:withdrawal:update'),
    ('business-setting:manager', 'setting:work:view'),
    ('business-setting:manager', 'setting:work:update'),
    ('business-setting:manager', 'setting:referral-level:view'),
    ('business-setting:manager', 'setting:referral-level:update'),
    ('business-setting:manager', 'setting:customer-support:view'),
    ('business-setting:manager', 'setting:customer-support:update'),
    ('business-setting:manager', 'setting:log:view'),
    ('support:manager', 'setting:customer-support:view'),
    ('support:manager', 'setting:customer-support:update'),
    ('customer:manager', 'customer:view'),
    ('customer:manager', 'customer:password:replace'),
    ('customer:manager', 'customer:payment-password:reset'),
    ('customer:manager', 'customer:status:update'),
    ('customer:manager', 'customer:real-customer:update'),
    ('customer:manager', 'customer:balance:add'),
    ('customer:manager', 'customer:balance:deduct'),
    ('customer:manager', 'customer:referral-tier:update'),
    ('customer:manager', 'customer:referral-tier:automatic'),
    ('customer:manager', 'customer:daily-earning-rate:update'),
    ('customer:manager', 'customer:withdrawal-account:manage'),
    ('finance:manager', 'finance:payment-channel:view'),
    ('finance:manager', 'finance:payment-channel:create'),
    ('finance:manager', 'finance:payment-channel:update'),
    ('finance:manager', 'finance:payment-bank:view'),
    ('finance:manager', 'finance:payment-bank:create'),
    ('finance:manager', 'finance:payment-bank:update'),
    ('finance:manager', 'finance:payment-bank:import'),
    ('finance:manager', 'finance:deposit-amount:view'),
    ('finance:manager', 'finance:deposit-amount:create'),
    ('finance:manager', 'finance:deposit-amount:update'),
    ('finance:manager', 'finance:deposit-amount:remove'),
    ('finance:manager', 'finance:withdrawal-amount:view'),
    ('finance:manager', 'finance:withdrawal-amount:create'),
    ('finance:manager', 'finance:withdrawal-amount:update'),
    ('finance:manager', 'finance:withdrawal-amount:remove'),
    ('finance:manager', 'finance:deposit:view'),
    ('finance:manager', 'finance:deposit:evidence:view'),
    ('finance:manager', 'finance:deposit:complete'),
    ('finance:manager', 'finance:withdrawal:view'),
    ('finance:manager', 'finance:withdrawal:evidence:view'),
    ('finance:manager', 'finance:withdrawal:approve'),
    ('finance:manager', 'finance:withdrawal:reject'),
    ('finance:manager', 'finance:withdrawal:transfer'),
    ('finance:manager', 'finance:withdrawal:transfer-acknowledged'),
    ('finance:manager', 'finance:withdrawal:transfer-succeeded'),
    ('finance:manager', 'finance:withdrawal:transfer-failed'),
    ('finance:manager', 'finance:withdrawal:recipient'),
    ('finance:manager', 'finance:withdrawal:terminate'),
    ('finance:manager', 'finance:withdrawal:remark'),
    ('finance:manager', 'finance:payment-transaction:view'),
    ('finance:manager', 'customer-ledger:viewer'),
    ('deposit:manager', 'finance:deposit:view'),
    ('deposit:manager', 'finance:deposit:evidence:view'),
    ('deposit:manager', 'finance:deposit:complete'),
    ('deposit:operator', 'finance:deposit:view'),
    ('deposit:operator', 'finance:deposit:evidence:view'),
    ('deposit:operator', 'finance:deposit:complete'),
    ('withdrawal:manager', 'finance:withdrawal:view'),
    ('withdrawal:manager', 'finance:withdrawal:evidence:view'),
    ('withdrawal:manager', 'finance:withdrawal:approve'),
    ('withdrawal:manager', 'finance:withdrawal:reject'),
    ('withdrawal:manager', 'finance:withdrawal:transfer'),
    ('withdrawal:manager', 'finance:withdrawal:transfer-acknowledged'),
    ('withdrawal:manager', 'finance:withdrawal:transfer-succeeded'),
    ('withdrawal:manager', 'finance:withdrawal:transfer-failed'),
    ('withdrawal:manager', 'finance:withdrawal:recipient'),
    ('withdrawal:manager', 'finance:withdrawal:terminate'),
    ('withdrawal:manager', 'finance:withdrawal:remark'),
    ('content:manager', 'content:banner:view'),
    ('content:manager', 'content:banner:create'),
    ('content:manager', 'content:banner:update'),
    ('content:manager', 'content:banner:enable'),
    ('content:manager', 'content:banner:disable'),
    ('content:manager', 'content:banner:remove'),
    ('content:manager', 'content:news:view'),
    ('content:manager', 'content:news:create'),
    ('content:manager', 'content:news:update'),
    ('content:manager', 'content:news:enable'),
    ('content:manager', 'content:news:disable'),
    ('content:manager', 'content:news:view-count'),
    ('content:manager', 'content:news:remove'),
    ('content:manager', 'content:announcement:view'),
    ('content:manager', 'content:announcement:create'),
    ('content:manager', 'content:announcement:update'),
    ('content:manager', 'content:announcement:enable'),
    ('content:manager', 'content:announcement:disable'),
    ('content:manager', 'content:announcement:remove'),
    ('content:manager', 'content:about-us:view'),
    ('content:manager', 'content:about-us:update'),
    ('market:manager', 'market:category:view'),
    ('market:manager', 'market:category:create'),
    ('market:manager', 'market:category:update'),
    ('market:manager', 'market:category:remove'),
    ('market:manager', 'market:product:view'),
    ('market:manager', 'market:product:create'),
    ('market:manager', 'market:product:update'),
    ('market:manager', 'market:product:remove');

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
SELECT DISTINCT legacy_role_code
  FROM admin_capability_legacy_role_map;
INSERT INTO admin_capability_retired_role_seed (code)
VALUES ('payment-channel:viewer');

DROP TEMPORARY TABLE IF EXISTS admin_capability_expected_legacy_role;
CREATE TEMPORARY TABLE admin_capability_expected_legacy_role (
    code varchar(255) NOT NULL PRIMARY KEY
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_expected_legacy_role (code)
SELECT code FROM admin_capability_retained_role_seed;
INSERT INTO admin_capability_expected_legacy_role (code)
SELECT code FROM admin_capability_retired_role_seed;

DROP TEMPORARY TABLE IF EXISTS admin_capability_expected_legacy_permission;
CREATE TEMPORARY TABLE admin_capability_expected_legacy_permission (
    role_code varchar(255) NOT NULL,
    permission_code varchar(255) NOT NULL,
    PRIMARY KEY (role_code, permission_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_expected_legacy_permission (
    role_code, permission_code
)
SELECT retained.code, permission.permission_code
  FROM admin_capability_retained_role_seed retained
  JOIN admin_capability_role_permission_seed permission
    ON permission.role_code = retained.code;

INSERT INTO admin_capability_expected_legacy_permission (
    role_code, permission_code
)
SELECT DISTINCT map.legacy_role_code, permission.permission_code
  FROM admin_capability_legacy_role_map map
  JOIN admin_capability_role_permission_seed permission
    ON permission.role_code = map.capability_role_code;

DELETE FROM admin_capability_expected_legacy_permission
 WHERE (role_code = 'customer:manager'
        AND permission_code = 'POST:/payment-bank/list')
    OR (role_code = 'withdrawal:manager'
        AND permission_code = 'POST:/payment-bank/list')
    OR (role_code = 'deposit:operator'
        AND permission_code = 'POST:/payment-channel/list');

INSERT INTO admin_capability_expected_legacy_permission (
    role_code, permission_code
)
VALUES ('payment-channel:viewer', 'POST:/payment-channel/list');

DROP TEMPORARY TABLE IF EXISTS admin_capability_expected_legacy_menu;
CREATE TEMPORARY TABLE admin_capability_expected_legacy_menu (
    role_code varchar(255) NOT NULL,
    menu_name varchar(255) NOT NULL,
    PRIMARY KEY (role_code, menu_name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_expected_legacy_menu (role_code, menu_name)
SELECT retained.code, menu.menu_name
  FROM admin_capability_retained_role_seed retained
  JOIN admin_capability_role_menu_seed menu
    ON menu.role_code = retained.code;

INSERT INTO admin_capability_expected_legacy_menu (role_code, menu_name)
SELECT DISTINCT map.legacy_role_code, menu.menu_name
  FROM admin_capability_legacy_role_map map
  JOIN admin_capability_role_menu_seed menu
    ON menu.role_code = map.capability_role_code;

DROP TEMPORARY TABLE IF EXISTS admin_capability_migration_issue;
CREATE TEMPORARY TABLE admin_capability_migration_issue (
    issue_type varchar(80) NOT NULL,
    source_id varchar(500) NOT NULL,
    PRIMARY KEY (issue_type, source_id)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'ROLE_CATALOG_SIZE', CAST(COUNT(*) AS CHAR)
  FROM admin_capability_role_seed
HAVING COUNT(*) <> 92;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_ROLE_CARDINALITY', expected.code
  FROM admin_capability_expected_legacy_role expected
  LEFT JOIN az_role role
    ON role.code = expected.code
   AND role.del = 0
 GROUP BY expected.code
HAVING COUNT(role.id) <> 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'LEGACY_BUILT_IN_MISMATCH',
       CONCAT(role.code, ':', role.built_in)
  FROM az_role role
  JOIN admin_capability_expected_legacy_role expected
    ON expected.code = role.code
 WHERE role.del = 0
   AND role.code <> 'payment-channel:viewer'
   AND role.built_in <> 1;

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
SELECT 'REQUIRED_PERMISSION_MISSING', seed.permission_code
  FROM admin_capability_role_permission_seed seed
  LEFT JOIN az_permission permission
    ON permission.code = seed.permission_code
   AND permission.del = 0
 WHERE permission.id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'REQUIRED_MENU_MISSING', seed.menu_name
  FROM admin_capability_role_menu_seed seed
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
SELECT 'DUPLICATE_USER_ROLE',
       CONCAT(user_id, ':', role_id)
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
SELECT 'DUPLICATE_ROLE_PERMISSION',
       CONCAT(role_id, ':', permission_id)
  FROM az_role_permission
 WHERE del = 0
 GROUP BY role_id, permission_id
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DUPLICATE_ROLE_MENU',
       CONCAT(role_id, ':', menu_id)
  FROM az_role_menu
 WHERE del = 0
 GROUP BY role_id, menu_id
HAVING COUNT(*) > 1;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DANGLING_USER_ROLE', CAST(binding.id AS CHAR)
  FROM az_user_role binding
  LEFT JOIN az_user rbac_user
    ON rbac_user.id = binding.user_id
   AND rbac_user.del = 0
  LEFT JOIN az_role role
    ON role.id = binding.role_id
   AND role.del = 0
 WHERE binding.del = 0
   AND (rbac_user.id IS NULL OR role.id IS NULL);

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DANGLING_ROLE_PERMISSION', CAST(binding.id AS CHAR)
  FROM az_role_permission binding
  LEFT JOIN az_role role
    ON role.id = binding.role_id
   AND role.del = 0
  LEFT JOIN az_permission permission
    ON permission.id = binding.permission_id
   AND permission.del = 0
 WHERE binding.del = 0
   AND (role.id IS NULL OR permission.id IS NULL);

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'DANGLING_ROLE_MENU', CAST(binding.id AS CHAR)
  FROM az_role_menu binding
  LEFT JOIN az_role role
    ON role.id = binding.role_id
   AND role.del = 0
  LEFT JOIN az_menu menu
    ON menu.id = binding.menu_id
   AND menu.del = 0
 WHERE binding.del = 0
   AND (role.id IS NULL OR menu.id IS NULL);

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
SELECT user_binding.user_id, permission_seed.permission_code
  FROM az_user_role user_binding
  JOIN az_role legacy_role
    ON legacy_role.id = user_binding.role_id
   AND legacy_role.del = 0
  JOIN admin_capability_legacy_role_map map
    ON map.legacy_role_code = legacy_role.code
  JOIN admin_capability_role_permission_seed permission_seed
    ON permission_seed.role_code = map.capability_role_code
 WHERE user_binding.del = 0;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'PAYMENT_CHANNEL_VIEWER_UNMAPPABLE', CAST(binding.user_id AS CHAR)
  FROM az_user_role binding
  JOIN az_role role
    ON role.id = binding.role_id
   AND role.del = 0
 WHERE binding.del = 0
   AND role.code = 'payment-channel:viewer'
   AND NOT EXISTS (
       SELECT 1
         FROM admin_capability_projected_permission projected
        WHERE projected.user_id = binding.user_id
          AND projected.permission_code = 'POST:/payment-channel/list'
   );

SELECT 'CUSTOM_ROLE' AS report_type,
       role.code,
       role.name,
       CASE WHEN role.name LIKE '%员%' THEN 1 ELSE 0 END
           AS name_contains_yuan,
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
DROP PROCEDURE IF EXISTS migrate_admin_capability_roles_ec6156dd;

DELIMITER $$
CREATE PROCEDURE migrate_admin_capability_roles_ec6156dd()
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

DROP TEMPORARY TABLE IF EXISTS admin_capability_before_legacy_binding;
CREATE TEMPORARY TABLE admin_capability_before_legacy_binding (
    user_id bigint NOT NULL,
    role_code varchar(255) NOT NULL,
    PRIMARY KEY (user_id, role_code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO admin_capability_before_legacy_binding (user_id, role_code)
SELECT DISTINCT binding.user_id, role.code
  FROM az_user_role binding
  JOIN az_role role
    ON role.id = binding.role_id
   AND role.del = 0
  JOIN admin_capability_retired_role_seed retired
    ON retired.code = role.code
 WHERE binding.del = 0;

SELECT 'SUBJECT_PERMISSION_BEFORE' AS report_type,
       before_access.user_id AS rbac_subject_id,
       before_access.permission_code AS access_code
  FROM admin_capability_before_permission before_access
 WHERE EXISTS (
       SELECT 1
         FROM admin_capability_before_legacy_binding affected
        WHERE affected.user_id = before_access.user_id
 )
 ORDER BY before_access.user_id, before_access.permission_code;

SELECT 'SUBJECT_MENU_BEFORE' AS report_type,
       before_access.user_id AS rbac_subject_id,
       before_access.menu_name AS access_code
  FROM admin_capability_before_menu before_access
 WHERE EXISTS (
       SELECT 1
         FROM admin_capability_before_legacy_binding affected
        WHERE affected.user_id = before_access.user_id
 )
 ORDER BY before_access.user_id, before_access.menu_name;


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
SELECT DISTINCT 0, UTC_TIMESTAMP(6), NULL,
       binding.user_id, capability_role.id
  FROM az_user_role binding
  JOIN az_role legacy_role
    ON legacy_role.id = binding.role_id
   AND legacy_role.del = 0
  JOIN admin_capability_legacy_role_map map
    ON map.legacy_role_code = legacy_role.code
  JOIN az_role capability_role
    ON capability_role.code = map.capability_role_code
   AND capability_role.del = 0
 WHERE binding.del = 0
   AND NOT EXISTS (
       SELECT 1
         FROM az_user_role current_binding
        WHERE current_binding.user_id = binding.user_id
          AND current_binding.role_id = capability_role.id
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
  LEFT JOIN admin_capability_after_permission after_access
    ON after_access.user_id = before_access.user_id
   AND after_access.permission_code = before_access.permission_code
 WHERE after_access.user_id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'EFFECTIVE_PERMISSION_UNAPPROVED_ADDITION',
       CONCAT(after_access.user_id, ':', after_access.permission_code)
  FROM admin_capability_after_permission after_access
  LEFT JOIN admin_capability_before_permission before_access
    ON before_access.user_id = after_access.user_id
   AND before_access.permission_code = after_access.permission_code
 WHERE before_access.user_id IS NULL
   AND NOT EXISTS (
       SELECT 1
         FROM admin_capability_before_legacy_binding source_binding
        WHERE source_binding.user_id = after_access.user_id
          AND (
              (after_access.permission_code = 'POST:/payment-channel/list'
               AND source_binding.role_code = 'deposit:operator')
              OR
              (after_access.permission_code = 'POST:/payment-bank/list'
               AND source_binding.role_code IN (
                   'customer:manager', 'withdrawal:manager'
               ))
          )
   );

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'EFFECTIVE_MENU_REMOVED',
       CONCAT(before_access.user_id, ':', before_access.menu_name)
  FROM admin_capability_before_menu before_access
  LEFT JOIN admin_capability_after_menu after_access
    ON after_access.user_id = before_access.user_id
   AND after_access.menu_name = before_access.menu_name
 WHERE after_access.user_id IS NULL;

INSERT INTO admin_capability_migration_issue (issue_type, source_id)
SELECT 'EFFECTIVE_MENU_ADDED',
       CONCAT(after_access.user_id, ':', after_access.menu_name)
  FROM admin_capability_after_menu after_access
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

CALL migrate_admin_capability_roles_ec6156dd();
DROP PROCEDURE migrate_admin_capability_roles_ec6156dd;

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
       (SELECT COUNT(*) FROM admin_capability_role_seed) AS capability_role_count,
       (SELECT COUNT(*) FROM admin_capability_before_legacy_binding)
           AS migrated_legacy_binding_count;

DROP TEMPORARY TABLE admin_capability_migration_transaction_gate;
DROP TEMPORARY TABLE admin_capability_after_menu;
DROP TEMPORARY TABLE admin_capability_after_permission;
DROP TEMPORARY TABLE admin_capability_before_legacy_binding;
DROP TEMPORARY TABLE admin_capability_before_menu;
DROP TEMPORARY TABLE admin_capability_before_permission;
DROP TEMPORARY TABLE admin_capability_migration_gate;
DROP TEMPORARY TABLE admin_capability_projected_permission;
DROP TEMPORARY TABLE admin_capability_migration_issue;
DROP TEMPORARY TABLE admin_capability_expected_legacy_menu;
DROP TEMPORARY TABLE admin_capability_expected_legacy_permission;
DROP TEMPORARY TABLE admin_capability_expected_legacy_role;
DROP TEMPORARY TABLE admin_capability_retired_role_seed;
DROP TEMPORARY TABLE admin_capability_retained_role_seed;
DROP TEMPORARY TABLE admin_capability_legacy_role_map;
DROP TEMPORARY TABLE admin_capability_role_menu_seed;
DROP TEMPORARY TABLE admin_capability_role_permission_seed;
DROP TEMPORARY TABLE admin_capability_role_seed;
