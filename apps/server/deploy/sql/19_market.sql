-- Market Earning Product schema, permissions, and Admin menus.
-- Depends on scripts 01 through 18.

SET NAMES utf8mb4;

DROP TRIGGER IF EXISTS nv_customer_product_ledger_reject_update;
DROP TRIGGER IF EXISTS nv_customer_product_ledger_reject_delete;

CREATE TABLE IF NOT EXISTS nv_product_category (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Product Category ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT 'Repository deletion marker; Market deletes physically',
    create_time datetime(6) NOT NULL COMMENT 'Created at UTC',
    update_time datetime(6) DEFAULT NULL COMMENT 'Updated at UTC',
    name varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL,
    code varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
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
  COMMENT='Market Product Category';

ALTER TABLE nv_product_category
    DROP CHECK ck_product_category_code,
    ADD CONSTRAINT ck_product_category_code
        CHECK (code REGEXP '^[A-Za-z][A-Za-z0-9_]{0,63}$');

CREATE TABLE IF NOT EXISTS nv_product (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Product ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT 'Repository deletion marker; Market deletes physically',
    create_time datetime(6) NOT NULL COMMENT 'Created at UTC',
    update_time datetime(6) DEFAULT NULL COMMENT 'Updated at UTC',
    category_id bigint NOT NULL COMMENT 'Product Category ID',
    name varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL,
    image varchar(1024) NOT NULL COMMENT 'Managed Image Object Key',
    period_days smallint unsigned NOT NULL,
    amount decimal(12,2) NOT NULL,
    daily_earning_rate decimal(5,2) NOT NULL COMMENT 'Percentage per Work Date',
    level tinyint unsigned NOT NULL,
    status varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_name (name),
    UNIQUE KEY uk_product_category_level (category_id, level),
    KEY idx_product_category (category_id),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id)
        REFERENCES nv_product_category (id),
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
  COMMENT='Market Earning Product';

CREATE TABLE IF NOT EXISTS nv_customer_product_order (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Customer Product Order ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT 'Deletion marker; successful orders are never deleted',
    create_time datetime(6) NOT NULL COMMENT 'Created at UTC',
    update_time datetime(6) DEFAULT NULL COMMENT 'Updated at UTC',
    order_no varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    customer_id bigint NOT NULL,
    product_id bigint NOT NULL,
    start_time datetime(6) NOT NULL,
    end_time datetime(6) NOT NULL,
    completed_days smallint unsigned NOT NULL DEFAULT 0,
    amount decimal(12,2) NOT NULL,
    earned_amount decimal(19,2) NOT NULL DEFAULT 0.00,
    earning_balance decimal(19,2) NOT NULL DEFAULT 0.00,
    last_earning decimal(12,2) NOT NULL DEFAULT 0.00,
    last_earning_date date DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_product_order_no (order_no),
    KEY idx_customer_product_order (customer_id, product_id, end_time),
    KEY idx_customer_order_created (customer_id, create_time, id),
    CONSTRAINT fk_customer_product_order_customer FOREIGN KEY (customer_id)
        REFERENCES nv_customer (id),
    CONSTRAINT fk_customer_product_order_product FOREIGN KEY (product_id)
        REFERENCES nv_product (id),
    CONSTRAINT ck_customer_product_order_interval CHECK (end_time > start_time),
    CONSTRAINT ck_customer_product_order_amounts CHECK (
        amount > 0 AND earned_amount >= 0 AND earning_balance >= 0
        AND earning_balance <= earned_amount AND last_earning >= 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Customer Earning Product Order';

CREATE TABLE IF NOT EXISTS nv_customer_product_ledger (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Customer Product Ledger Entry ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT 'Deletion marker; ledger entries are immutable',
    create_time datetime(6) NOT NULL COMMENT 'Created at UTC',
    update_time datetime(6) DEFAULT NULL COMMENT 'Never updated',
    order_id bigint NOT NULL,
    order_no varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    customer_id bigint NOT NULL,
    product_id bigint NOT NULL,
    level tinyint unsigned NOT NULL,
    type tinyint unsigned NOT NULL COMMENT '1 EARNING, 2 TRANSFER_IN, 3 TRANSFER_OUT',
    amount decimal(19,2) NOT NULL,
    work_date date DEFAULT NULL COMMENT 'UTC Work Date for EARNING only',
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_ledger_work (order_id, type, work_date),
    KEY idx_customer_product_ledger (customer_id, create_time, id),
    KEY idx_customer_product_ledger_product (customer_id, product_id, create_time, id),
    CONSTRAINT fk_product_ledger_order FOREIGN KEY (order_id)
        REFERENCES nv_customer_product_order (id),
    CONSTRAINT fk_product_ledger_customer FOREIGN KEY (customer_id)
        REFERENCES nv_customer (id),
    CONSTRAINT fk_product_ledger_product FOREIGN KEY (product_id)
        REFERENCES nv_product (id),
    CONSTRAINT ck_product_ledger_level CHECK (level BETWEEN 1 AND 255),
    CONSTRAINT ck_product_ledger_type CHECK (type IN (1, 2, 3)),
    CONSTRAINT ck_product_ledger_amount CHECK (amount > 0),
    CONSTRAINT ck_product_ledger_work_date CHECK (
        (type = 1 AND work_date IS NOT NULL)
        OR (type IN (2, 3) AND work_date IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Immutable Customer Earning Product Ledger Entry';

CREATE TRIGGER nv_customer_product_ledger_reject_update
BEFORE UPDATE ON nv_customer_product_ledger
FOR EACH ROW SIGNAL SQLSTATE '45000'
SET MESSAGE_TEXT = 'Customer Product Ledger Entries are immutable';

CREATE TRIGGER nv_customer_product_ledger_reject_delete
BEFORE DELETE ON nv_customer_product_ledger
FOR EACH ROW SIGNAL SQLSTATE '45000'
SET MESSAGE_TEXT = 'Customer Product Ledger Entries are immutable';

DROP TEMPORARY TABLE IF EXISTS market_role_seed;
CREATE TEMPORARY TABLE market_role_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    name varchar(255) NOT NULL,
    remark varchar(500) DEFAULT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO market_role_seed (code, name, remark)
VALUES ('market:manager', 'Market 管理员', '管理 Product Category 和 Product');

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.name, seed.remark, 1
FROM market_role_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_role role WHERE role.code = seed.code);

UPDATE az_role role
JOIN market_role_seed seed ON seed.code = role.code
SET role.del = 0, role.name = seed.name, role.remark = seed.remark,
    role.built_in = 1, role.update_time = UTC_TIMESTAMP(6);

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
    ('POST:/market/category/create', '/market/category/create', 'POST', 'market:manager', 0),
    ('POST:/market/category/update', '/market/category/update', 'POST', 'market:manager', 0),
    ('POST:/market/category/remove/{id}', '/market/category/remove/{id}', 'POST', 'market:manager', 0),
    ('POST:/market/category/list', '/market/category/list', 'POST', 'market:manager', 0),
    ('POST:/market/product/create', '/market/product/create', 'POST', 'market:manager', 0),
    ('POST:/market/product/update', '/market/product/update', 'POST', 'market:manager', 0),
    ('POST:/market/product/remove/{id}', '/market/product/remove/{id}', 'POST', 'market:manager', 0),
    ('POST:/market/product/page', '/market/product/page', 'POST', 'market:manager', 0),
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
    menu_order int NOT NULL,
    title varchar(255) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO market_menu_seed
    (name, parent_name, type, access_code, path, component, icon, menu_order, title)
VALUES
    ('MarketManagement', 'ROOT', 'catalog', NULL, '/market-management',
     'BasicLayout', 'lucide:store', 40, 'menu.market.title'),
    ('ProductCategory', 'MarketManagement', 'menu', NULL,
     '/market-management/category', '/market/category/index', 'lucide:folders', 10,
     'menu.market.category.title'),
    ('Product', 'MarketManagement', 'menu', NULL,
     '/market-management/product', '/market/product/index', 'lucide:package', 20,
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

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL,
       0,
       seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.icon, seed.menu_order, seed.title, 1
FROM market_menu_seed seed
WHERE seed.parent_name = 'ROOT'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.icon,
       seed.menu_order, seed.title, 1
FROM market_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.type = 'menu'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.icon,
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
    menu.icon = seed.icon,
    menu.`order` = seed.menu_order,
    menu.title = seed.title,
    menu.built_in = 1,
    menu.update_time = UTC_TIMESTAMP(6)
WHERE seed.parent_name = 'ROOT' OR parent.id IS NOT NULL;

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
FROM az_role role
JOIN az_menu menu ON menu.name IN (SELECT name FROM market_menu_seed) AND menu.del = 0
WHERE role.code = 'market:manager' AND role.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id = role.id AND binding.menu_id = menu.id AND binding.del = 0
  );

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
FROM sys_admin admin
JOIN az_role role ON role.code = 'market:manager' AND role.del = 0
WHERE admin.username = 'admin' AND admin.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_user_role binding
      WHERE binding.user_id = admin.user_id AND binding.role_id = role.id AND binding.del = 0
  );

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
DROP TEMPORARY TABLE IF EXISTS market_role_seed;
