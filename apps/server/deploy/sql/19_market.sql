-- 收益产品的数据结构、权限和管理菜单。
-- 依赖先执行 01 至 18。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_product_category (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '框架保留的删除标记，正常记录为 0；市场管理的删除路径直接物理删除符合条件的记录',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    name varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL COMMENT '产品分类展示名称',
    code varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '产品分类唯一业务编码；分类被任意产品引用后不可修改',
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_category_name (name),
    UNIQUE KEY uk_product_category_code (code),
    CONSTRAINT ck_product_category_name CHECK (
        CHAR_LENGTH(name) BETWEEN 1 AND 100
        AND name NOT REGEXP '^[[:space:]]|[[:space:]]$'
        AND name NOT REGEXP '[[:cntrl:]]'
    ),
    CONSTRAINT ck_product_category_code CHECK (code REGEXP '^[A-Za-z][A-Za-z0-9_]{0,63}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='收益产品分类';

ALTER TABLE nv_product_category
    DROP CHECK ck_product_category_code,
    ADD CONSTRAINT ck_product_category_code
        CHECK (code REGEXP '^[A-Za-z][A-Za-z0-9_]{0,63}$');

CREATE TABLE IF NOT EXISTS nv_product (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '框架保留的删除标记，正常记录为 0；市场管理的删除路径直接物理删除符合条件的记录',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    category_id bigint NOT NULL COMMENT '产品所属分类主键，创建后不可修改',
    name varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL COMMENT '收益产品展示名称',
    image varchar(1024) NOT NULL COMMENT '托管图片的稳定对象键，业务记录不存储展示 URL',
    period_days smallint unsigned NOT NULL COMMENT '持续的连续自然日数，1 至 3650；非工作日仍消耗期限，成功购买后由业务限制修改',
    amount decimal(19,2) NOT NULL COMMENT '购买该产品所需的本金，单位为 NGN、最多两位小数，范围 0.01 至 9999999999.99；有成功订单后不可修改',
    daily_earning_rate decimal(5,2) NOT NULL COMMENT '产品默认日收益率，按订单本金计算，单位为百分比、最多两位小数，范围 0.01 至 100.00；客户覆盖值优先，有成功订单后不可修改',
    level tinyint unsigned NOT NULL COMMENT '分类内的产品等级，取 1 至 255，与推荐层级和推荐档位不同；创建后不可修改',
    status varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '是否允许新购买：ENABLED 启用、DISABLED 停用；不影响既有订单领取和转出收益',
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_name (name),
    UNIQUE KEY uk_product_category_level (category_id, level),
    KEY idx_product_category (category_id),
    CONSTRAINT ck_product_name CHECK (
        CHAR_LENGTH(name) BETWEEN 1 AND 100
        AND name NOT REGEXP '^[[:space:]]|[[:space:]]$'
        AND name NOT REGEXP '[[:cntrl:]]'
    ),
    CONSTRAINT ck_product_period CHECK (period_days BETWEEN 1 AND 3650),
    CONSTRAINT ck_product_amount CHECK (amount BETWEEN 0.01 AND 9999999999.99),
    CONSTRAINT ck_product_daily_rate CHECK (daily_earning_rate BETWEEN 0.01 AND 100.00),
    CONSTRAINT ck_product_level CHECK (level BETWEEN 1 AND 255),
    CONSTRAINT ck_product_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='收益产品配置；已使用产品的本金、周期和默认收益率由业务限制修改';

CREATE TABLE IF NOT EXISTS nv_customer_product_order (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '框架保留的删除标记，正常记录为 0；成功购买的订单由业务长期保留，不提供删除流程',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    order_no varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '收益产品订单的唯一业务编号',
    customer_id bigint NOT NULL COMMENT '客户主键，与 RBAC 用户主键不同',
    product_id bigint NOT NULL COMMENT '收益产品主键',
    start_time datetime(6) NOT NULL COMMENT '订单购买生效时间，使用 UTC 时间点',
    end_time datetime(6) NOT NULL COMMENT '订单到期 UTC 时间点；按购买时工作时区的购买日加连续自然日周期取当地零点，到达即不可领取收益',
    completed_days smallint unsigned NOT NULL DEFAULT 0 COMMENT '该订单已成功领取工作收益的次数；不等于已经过的自然日数',
    amount decimal(19,2) NOT NULL COMMENT '购买时锁定的订单本金，单位为 NGN、两位小数，不属于可转出的收益余额',
    earned_amount decimal(19,2) NOT NULL DEFAULT 0.00 COMMENT '订单累计已产生收益，单位为 NGN、两位小数，不因收益转出减少',
    earning_balance decimal(19,2) NOT NULL DEFAULT 0.00 COMMENT '尚未转入客户可用余额的收益，单位为 NGN、两位小数，不包含订单本金',
    last_earning decimal(19,2) NOT NULL DEFAULT 0.00 COMMENT '最近一次领取的工作收益，单位为 NGN、两位小数；未领取时为零',
    last_earning_date date DEFAULT NULL COMMENT '最近一次领取收益的工作日期，按当次工作配置时区确定；未领取时为空',
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_product_order_no (order_no),
    KEY idx_customer_product_order (customer_id, product_id, end_time),
    KEY idx_customer_product_order_product (product_id),
    KEY idx_customer_order_created (customer_id, create_time, id),
    CONSTRAINT ck_customer_product_order_interval CHECK (end_time > start_time),
    CONSTRAINT ck_customer_product_order_amounts CHECK (
        amount > 0 AND earned_amount >= 0 AND earning_balance >= 0
        AND earning_balance <= earned_amount AND last_earning >= 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='客户收益产品订单及累计收益快照；本金不可转出';

CREATE TABLE IF NOT EXISTS nv_customer_product_ledger (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '框架保留删除标记，正常为 0；产品流水业务只追加，不表示数据库禁止修改',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '框架保留的 UTC 更新时间；产品流水业务只追加，正常为 NULL，不表示数据库禁止更新',
    order_id bigint NOT NULL COMMENT '客户收益产品订单主键',
    order_no varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '收益产品订单的唯一业务编号',
    customer_id bigint NOT NULL COMMENT '客户主键，与 RBAC 用户主键不同',
    product_id bigint NOT NULL COMMENT '收益产品主键',
    level tinyint unsigned NOT NULL COMMENT '记录流水时的产品等级，与推荐层级不同',
    type tinyint unsigned NOT NULL COMMENT '产品资金事件：1 工作收益 EARNING、2 本金转入 TRANSFER_IN、3 收益转出 TRANSFER_OUT',
    amount decimal(19,2) NOT NULL COMMENT '该事件的正数金额，单位为 NGN、两位小数；资金方向由流水类型表达，不使用负号',
    work_date date DEFAULT NULL COMMENT '收益所属工作配置时区的日历日；仅 type = 1 的工作收益有值，本金转入和收益转出为 NULL',
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_ledger_work (order_id, type, work_date),
    KEY idx_customer_product_ledger (customer_id, create_time, id),
    KEY idx_customer_product_ledger_product (customer_id, product_id, create_time, id),
    KEY idx_product_ledger_product (product_id),
    KEY idx_product_ledger_earning_statistics
        (type, del, create_time, customer_id, id),
    CONSTRAINT ck_product_ledger_level CHECK (level BETWEEN 1 AND 255),
    CONSTRAINT ck_product_ledger_type CHECK (type IN (1, 2, 3)),
    CONSTRAINT ck_product_ledger_amount CHECK (amount > 0),
    CONSTRAINT ck_product_ledger_work_date CHECK (
        (type = 1 AND work_date IS NOT NULL)
        OR (type IN (2, 3) AND work_date IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='订单本金转入、工作收益及收益转出的业务证据，关系由应用维护';

DROP TEMPORARY TABLE IF EXISTS market_permission_seed;
CREATE TEMPORARY TABLE market_permission_seed (
    code varchar(320) NOT NULL PRIMARY KEY,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(100) NOT NULL,
    role_code varchar(255) DEFAULT NULL,
    public_access tinyint(1) NOT NULL DEFAULT 0
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO market_permission_seed
    (code, target_identifier, target_qualifier, role_code, public_access)
VALUES
    ('POST:/market/category/create', '/market/category/create', 'POST', NULL, 0),
    ('POST:/market/category/update', '/market/category/update', 'POST', NULL, 0),
    ('POST:/market/category/remove/{id}', '/market/category/remove/{id}', 'POST', NULL, 0),
    ('POST:/market/category/list', '/market/category/list', 'POST', NULL, 0),
    ('POST:/market/product/create', '/market/product/create', 'POST', NULL, 0),
    ('POST:/market/product/update', '/market/product/update', 'POST', NULL, 0),
    ('POST:/market/product/remove/{id}', '/market/product/remove/{id}', 'POST', NULL, 0),
    ('POST:/market/product/page', '/market/product/page', 'POST', NULL, 0),
    ('POST:/market/product/list', '/market/product/list', 'POST', NULL, 1),
    ('POST:/market/product/summary', '/market/product/summary', 'POST', 'customer', 0),
    ('POST:/market/order/purchase', '/market/order/purchase', 'POST', 'customer', 0),
    ('POST:/market/order/complete-work', '/market/order/complete-work', 'POST', 'customer', 0),
    ('POST:/market/order/transfer-out', '/market/order/transfer-out', 'POST', 'customer', 0),
    ('POST:/market/order/page', '/market/order/page', 'POST', 'customer', 0),
    ('POST:/market/ledger/page', '/market/ledger/page', 'POST', 'customer', 0);

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, seed.public_access, 1
FROM market_permission_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_permission permission WHERE permission.code = seed.code);

UPDATE az_permission permission
JOIN market_permission_seed seed ON seed.code = permission.code
SET permission.del = 0,
    permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = seed.target_qualifier,
    permission.public_access = seed.public_access,
    permission.built_in = 1,
    permission.update_time = UTC_TIMESTAMP(6);

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM market_permission_seed seed
JOIN az_role role ON role.code = seed.role_code AND role.del = 0
JOIN az_permission permission ON permission.code = seed.code AND permission.del = 0
WHERE seed.role_code IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_role_permission binding
      WHERE binding.role_id = role.id AND binding.permission_id = permission.id AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS market_menu_seed;
CREATE TEMPORARY TABLE market_menu_seed (
    name varchar(255) NOT NULL PRIMARY KEY,
    parent_name varchar(255) NOT NULL,
    type varchar(16) NOT NULL,
    access_code varchar(320) DEFAULT NULL,
    path varchar(560) DEFAULT NULL,
    component varchar(255) DEFAULT NULL,
    icon varchar(255) DEFAULT NULL,
    keep_alive tinyint(1) NOT NULL DEFAULT 0,
    menu_order int NOT NULL,
    title varchar(255) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO market_menu_seed
    (name, parent_name, type, access_code, path, component, icon, menu_order, title)
VALUES
    ('MarketManagement', 'ROOT', 'catalog', NULL, '/market',
     'BasicLayout', 'lucide:store', 40, 'menu.market.title'),
    ('ProductCategory', 'MarketManagement', 'menu', NULL,
     '/market/category', '/market/category/index', 'lucide:folders', 10,
     'menu.market.category.title'),
    ('Product', 'MarketManagement', 'menu', NULL,
     '/market/product', '/market/product/index', 'lucide:package', 20,
     'menu.market.product.title'),
    ('ProductCategoryCreate', 'ProductCategory', 'button', 'market:category:create',
     NULL, NULL, NULL, 1, 'menu.market.category.create'),
    ('ProductCategoryUpdate', 'ProductCategory', 'button', 'market:category:update',
     NULL, NULL, NULL, 2, 'menu.market.category.update'),
    ('ProductCategoryRemove', 'ProductCategory', 'button', 'market:category:remove',
     NULL, NULL, NULL, 3, 'menu.market.category.remove'),
    ('ProductCreate', 'Product', 'button', 'market:product:create',
     NULL, NULL, NULL, 1, 'menu.market.product.create'),
    ('ProductUpdate', 'Product', 'button', 'market:product:update',
     NULL, NULL, NULL, 2, 'menu.market.product.update'),
    ('ProductRemove', 'Product', 'button', 'market:product:remove',
     NULL, NULL, NULL, 3, 'menu.market.product.remove');

UPDATE market_menu_seed
SET keep_alive = 1
WHERE name IN ('ProductCategory', 'Product');

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL,
       0,
       seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.keep_alive, seed.icon, seed.menu_order, seed.title, 1
FROM market_menu_seed seed
WHERE seed.parent_name = 'ROOT'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM market_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.type = 'menu'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM market_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.type = 'button'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

UPDATE az_menu menu
JOIN market_menu_seed seed ON seed.name = menu.name
LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
SET menu.del = 0,
    menu.pid = CASE WHEN seed.parent_name = 'ROOT' THEN 0 ELSE parent.id END,
    menu.type = seed.type,
    menu.status = 1,
    menu.access_code = seed.access_code,
    menu.path = seed.path,
    menu.component = seed.component,
    menu.keep_alive = seed.keep_alive,
    menu.icon = seed.icon,
    menu.`order` = seed.menu_order,
    menu.title = seed.title,
    menu.built_in = 1,
    menu.update_time = UTC_TIMESTAMP(6)
WHERE seed.parent_name = 'ROOT' OR parent.id IS NOT NULL;

DROP TEMPORARY TABLE IF EXISTS market_i18n_seed;
CREATE TEMPORARY TABLE market_i18n_seed (
    message_key varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    locale varchar(20) NOT NULL,
    i18n_value text NOT NULL,
    PRIMARY KEY (message_key, locale)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO market_i18n_seed (message_key, locale, i18n_value)
VALUES
    ('menu.market.title', 'en-US', 'Market'),
    ('menu.market.title', 'zh-CN', '收益产品'),
    ('menu.market.category.title', 'en-US', 'Product Categories'),
    ('menu.market.category.title', 'zh-CN', '产品分类'),
    ('menu.market.category.create', 'en-US', 'Create product category'),
    ('menu.market.category.create', 'zh-CN', '新增产品分类'),
    ('menu.market.category.update', 'en-US', 'Update product category'),
    ('menu.market.category.update', 'zh-CN', '修改产品分类'),
    ('menu.market.category.remove', 'en-US', 'Delete product category'),
    ('menu.market.category.remove', 'zh-CN', '删除产品分类'),
    ('menu.market.product.title', 'en-US', 'Products'),
    ('menu.market.product.title', 'zh-CN', '收益产品'),
    ('menu.market.product.create', 'en-US', 'Create product'),
    ('menu.market.product.create', 'zh-CN', '新增收益产品'),
    ('menu.market.product.update', 'en-US', 'Update product'),
    ('menu.market.product.update', 'zh-CN', '修改收益产品'),
    ('menu.market.product.remove', 'en-US', 'Delete product'),
    ('menu.market.product.remove', 'zh-CN', '删除收益产品');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', seed.message_key, seed.locale, seed.i18n_value, UTC_TIMESTAMP(6)
FROM market_i18n_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n message
    WHERE message.message_key = seed.message_key
      AND message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

DROP TEMPORARY TABLE IF EXISTS market_i18n_seed;
DROP TEMPORARY TABLE IF EXISTS market_menu_seed;
DROP TEMPORARY TABLE IF EXISTS market_permission_seed;
