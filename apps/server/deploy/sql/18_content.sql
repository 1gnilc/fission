-- Content management foundations and Customer Support Settings.
-- Depends on scripts 01 through 17.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_content_lock (
    name varchar(64) NOT NULL COMMENT '固定锁名称',
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='内容并发约束锁';

INSERT INTO nv_content_lock (name)
VALUES ('BANNER_ENABLE')
ON DUPLICATE KEY UPDATE name = VALUES(name);

DELETE FROM nv_content_lock
WHERE name = 'ANNOUNCEMENT_ENABLE';

CREATE TABLE IF NOT EXISTS nv_banner (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT '删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    image_object_key varchar(500) NOT NULL COMMENT 'Managed Image Object Key',
    sort int NOT NULL DEFAULT 0 COMMENT '展示顺序',
    enabled tinyint NOT NULL DEFAULT 0 COMMENT '启用状态',
    PRIMARY KEY (id),
    KEY idx_banner_enabled_order (enabled, del, sort, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Banner';

CREATE TABLE IF NOT EXISTS nv_news (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT '删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    cover_image_object_key varchar(500) NOT NULL COMMENT 'Cover Image Object Key',
    publication_time datetime(6) NOT NULL COMMENT 'Publication Time（UTC）',
    view_count bigint NOT NULL DEFAULT 0 COMMENT 'View Count',
    enabled tinyint NOT NULL DEFAULT 0 COMMENT '启用状态',
    PRIMARY KEY (id),
    KEY idx_news_enabled_publication (enabled, del, publication_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='News';

CREATE TABLE IF NOT EXISTS nv_news_variant (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    news_id bigint NOT NULL COMMENT 'News ID',
    locale varchar(20) NOT NULL COMMENT 'Content Locale',
    title varchar(255) NOT NULL COMMENT '标题',
    body mediumtext NOT NULL COMMENT '原样保存的 Body HTML',
    PRIMARY KEY (id),
    UNIQUE KEY uk_news_variant_locale (news_id, locale),
    KEY idx_news_variant_title (title)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='News Content Variant';

CREATE TABLE IF NOT EXISTS nv_announcement (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    del tinyint NOT NULL DEFAULT 0 COMMENT '删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    enabled tinyint NOT NULL DEFAULT 0 COMMENT '启用状态',
    published_at datetime(6) DEFAULT NULL COMMENT '最近一次发布时间（UTC）',
    scope varchar(32) NOT NULL COMMENT 'ALL_CUSTOMERS 或 SPECIFIC_CUSTOMERS',
    PRIMARY KEY (id),
    KEY idx_announcement_scope_enabled (
        scope, enabled, del, published_at, id
    ),
    CONSTRAINT ck_announcement_scope CHECK (
        scope IN ('ALL_CUSTOMERS', 'SPECIFIC_CUSTOMERS')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Announcement';

CREATE TABLE IF NOT EXISTS nv_announcement_variant (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    announcement_id bigint NOT NULL COMMENT 'Announcement ID',
    locale varchar(20) NOT NULL COMMENT 'Content Locale',
    title varchar(255) NOT NULL COMMENT '标题',
    body mediumtext NOT NULL COMMENT '原样保存的 Body HTML',
    PRIMARY KEY (id),
    UNIQUE KEY uk_announcement_variant_locale (announcement_id, locale)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Announcement Content Variant';

CREATE TABLE IF NOT EXISTS nv_announcement_recipient (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    announcement_id bigint NOT NULL COMMENT 'Targeted Announcement ID',
    customer_id bigint NOT NULL COMMENT 'Announcement Recipient Customer ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_announcement_recipient (announcement_id, customer_id),
    KEY idx_announcement_recipient_customer (customer_id, announcement_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Announcement Recipient';

CREATE TABLE IF NOT EXISTS nv_about_us_variant (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    locale varchar(20) NOT NULL COMMENT 'Content Locale',
    body mediumtext NOT NULL COMMENT '原样保存的 Body HTML',
    PRIMARY KEY (id),
    UNIQUE KEY uk_about_us_variant_locale (locale)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='About Us Content Variant';

ALTER TABLE nv_setting_log
    MODIFY COLUMN old_value varchar(4000) DEFAULT NULL COMMENT '变更前规范值',
    MODIFY COLUMN new_value varchar(4000) DEFAULT NULL COMMENT '变更后规范值';

INSERT INTO nv_setting (name, value)
SELECT 'SUPPORT_HOURS', '10:00 - 22:00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'SUPPORT_HOURS'
);

UPDATE az_role
SET del = 0,
    name = '客户支持管理员',
    remark = '管理客户支持设置',
    built_in = 1,
    update_time = UTC_TIMESTAMP(6)
WHERE code = 'support:manager';

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, 'support:manager',
       '客户支持管理员', '管理客户支持设置', 1
WHERE NOT EXISTS (SELECT 1 FROM az_role WHERE code = 'support:manager');

DROP TEMPORARY TABLE IF EXISTS customer_support_permission_seed;

UPDATE az_role
SET del = 0,
    name = '内容管理员',
    remark = '管理 Banner、News、Announcement 和 About Us',
    built_in = 1,
    update_time = UTC_TIMESTAMP(6)
WHERE code = 'content:manager';

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, 'content:manager',
       '内容管理员', '管理 Banner、News、Announcement 和 About Us', 1
WHERE NOT EXISTS (SELECT 1 FROM az_role WHERE code = 'content:manager');

DROP TEMPORARY TABLE IF EXISTS content_permission_seed;
CREATE TEMPORARY TABLE content_permission_seed (
    code varchar(255) NOT NULL,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(255) NOT NULL,
    public_access tinyint NOT NULL,
    PRIMARY KEY (code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO content_permission_seed
    (code, target_identifier, target_qualifier, public_access)
VALUES
    ('POST:/banner/page', '/banner/page', 'POST', 0),
    ('POST:/banner/create', '/banner/create', 'POST', 0),
    ('POST:/banner/update/{id}', '/banner/update/{id}', 'POST', 0),
    ('POST:/banner/enable/{id}', '/banner/enable/{id}', 'POST', 0),
    ('POST:/banner/disable/{id}', '/banner/disable/{id}', 'POST', 0),
    ('POST:/banner/remove/{id}', '/banner/remove/{id}', 'POST', 0),
    ('POST:/banner/enabled/list', '/banner/enabled/list', 'POST', 1),
    ('POST:/news/page', '/news/page', 'POST', 0),
    ('POST:/news/create', '/news/create', 'POST', 0),
    ('POST:/news/update/{id}', '/news/update/{id}', 'POST', 0),
    ('POST:/news/enable/{id}', '/news/enable/{id}', 'POST', 0),
    ('POST:/news/disable/{id}', '/news/disable/{id}', 'POST', 0),
    ('POST:/news/view-count/{id}', '/news/view-count/{id}', 'POST', 0),
    ('POST:/news/remove/{id}', '/news/remove/{id}', 'POST', 0),
    ('POST:/news/enabled/page', '/news/enabled/page', 'POST', 1),
    ('POST:/news/enabled/detail/{id}', '/news/enabled/detail/{id}', 'POST', 1),
    ('POST:/announcement/page', '/announcement/page', 'POST', 0),
    ('POST:/announcement/info/{id}', '/announcement/info/{id}', 'POST', 0),
    ('POST:/announcement/recipient/search', '/announcement/recipient/search', 'POST', 0),
    ('POST:/announcement/create', '/announcement/create', 'POST', 0),
    ('POST:/announcement/update/{id}', '/announcement/update/{id}', 'POST', 0),
    ('POST:/announcement/enable/{id}', '/announcement/enable/{id}', 'POST', 0),
    ('POST:/announcement/disable/{id}', '/announcement/disable/{id}', 'POST', 0),
    ('POST:/announcement/remove/{id}', '/announcement/remove/{id}', 'POST', 0),
    ('POST:/announcement/applicable/list', '/announcement/applicable/list', 'POST', 1),
    ('POST:/about-us/info', '/about-us/info', 'POST', 0),
    ('POST:/about-us/update', '/about-us/update', 'POST', 0),
    ('POST:/about-us/current', '/about-us/current', 'POST', 1);

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, seed.public_access, 1
FROM content_permission_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM az_permission permission WHERE permission.code = seed.code
);

UPDATE az_permission permission
JOIN content_permission_seed seed ON seed.code = permission.code
SET permission.del = 0,
    permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = seed.target_qualifier,
    permission.public_access = seed.public_access,
    permission.built_in = 1,
    permission.update_time = UTC_TIMESTAMP(6);

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM az_role role
JOIN az_permission permission
  ON permission.code IN (
      'POST:/banner/page', 'POST:/banner/create', 'POST:/banner/update/{id}',
      'POST:/banner/enable/{id}', 'POST:/banner/disable/{id}', 'POST:/banner/remove/{id}',
      'POST:/news/page', 'POST:/news/create', 'POST:/news/update/{id}',
      'POST:/news/enable/{id}', 'POST:/news/disable/{id}',
      'POST:/news/view-count/{id}', 'POST:/news/remove/{id}',
      'POST:/announcement/page', 'POST:/announcement/create',
      'POST:/announcement/info/{id}', 'POST:/announcement/recipient/search',
      'POST:/announcement/update/{id}', 'POST:/announcement/enable/{id}',
      'POST:/announcement/disable/{id}', 'POST:/announcement/remove/{id}',
      'POST:/about-us/info', 'POST:/about-us/update'
  )
 AND permission.del = 0
WHERE role.code = 'content:manager'
  AND role.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_role_permission binding
      WHERE binding.role_id = role.id
        AND binding.permission_id = permission.id
        AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS content_menu_seed;
CREATE TEMPORARY TABLE content_menu_seed (
    name varchar(255) NOT NULL,
    parent_name varchar(255) NOT NULL,
    type varchar(16) NOT NULL,
    access_code varchar(255) DEFAULT NULL,
    path varchar(500) DEFAULT NULL,
    component varchar(255) DEFAULT NULL,
    icon varchar(255) DEFAULT NULL,
    keep_alive tinyint(1) NOT NULL DEFAULT 0,
    menu_order int NOT NULL,
    title varchar(255) NOT NULL,
    PRIMARY KEY (name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO content_menu_seed
    (name, parent_name, type, access_code, path, component, icon, menu_order, title)
VALUES
    ('Content', 'ROOT', 'catalog', NULL, '/content', 'BasicLayout',
     'lucide:newspaper', 30, 'menu.content.title'),
    ('Banner', 'Content', 'menu', NULL, '/content/banner', '/content/banner/index',
     'lucide:gallery-horizontal', 10, 'menu.content.banner.title'),
    ('BannerCreate', 'Banner', 'button', 'content:banner:create', NULL, NULL,
     NULL, 1, 'menu.content.create'),
    ('BannerUpdate', 'Banner', 'button', 'content:banner:update', NULL, NULL,
     NULL, 2, 'menu.content.update'),
    ('BannerEnable', 'Banner', 'button', 'content:banner:enable', NULL, NULL,
     NULL, 3, 'menu.content.enable'),
    ('BannerDisable', 'Banner', 'button', 'content:banner:disable', NULL, NULL,
     NULL, 4, 'menu.content.disable'),
    ('BannerRemove', 'Banner', 'button', 'content:banner:remove', NULL, NULL,
     NULL, 5, 'menu.content.remove'),
    ('News', 'Content', 'menu', NULL, '/content/news', '/content/news/index',
     'lucide:newspaper', 20, 'menu.content.news.title'),
    ('NewsCreate', 'News', 'button', 'content:news:create', NULL, NULL,
     NULL, 1, 'menu.content.create'),
    ('NewsUpdate', 'News', 'button', 'content:news:update', NULL, NULL,
     NULL, 2, 'menu.content.update'),
    ('NewsEnable', 'News', 'button', 'content:news:enable', NULL, NULL,
     NULL, 3, 'menu.content.enable'),
    ('NewsDisable', 'News', 'button', 'content:news:disable', NULL, NULL,
     NULL, 4, 'menu.content.disable'),
    ('NewsViewCount', 'News', 'button', 'content:news:view-count', NULL, NULL,
     NULL, 5, 'menu.content.news.viewCount'),
    ('NewsRemove', 'News', 'button', 'content:news:remove', NULL, NULL,
     NULL, 6, 'menu.content.remove'),
    ('Announcement', 'Content', 'menu', NULL, '/content/announcement',
     '/content/announcement/index', 'lucide:megaphone', 30,
     'menu.content.announcement.title'),
    ('AnnouncementCreate', 'Announcement', 'button',
     'content:announcement:create', NULL, NULL, NULL, 1, 'menu.content.create'),
    ('AnnouncementUpdate', 'Announcement', 'button',
     'content:announcement:update', NULL, NULL, NULL, 2, 'menu.content.update'),
    ('AnnouncementEnable', 'Announcement', 'button',
     'content:announcement:enable', NULL, NULL, NULL, 3, 'menu.content.enable'),
    ('AnnouncementDisable', 'Announcement', 'button',
     'content:announcement:disable', NULL, NULL, NULL, 4, 'menu.content.disable'),
    ('AnnouncementRemove', 'Announcement', 'button',
     'content:announcement:remove', NULL, NULL, NULL, 5, 'menu.content.remove'),
    ('AboutUs', 'Content', 'menu', NULL, '/content/about-us',
     '/content/about-us/index', 'lucide:info', 40, 'menu.content.aboutUs.title'),
    ('AboutUsUpdate', 'AboutUs', 'button', 'content:about-us:update',
     NULL, NULL, NULL, 1, 'menu.content.update');

UPDATE content_menu_seed
SET keep_alive = 1
WHERE name IN ('Banner', 'News', 'Announcement');

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL,
       CASE WHEN seed.parent_name = 'ROOT' THEN 0 ELSE parent.id END,
       seed.type, 1, seed.access_code, seed.name, seed.path, seed.component,
       0, 0, seed.keep_alive, seed.icon, seed.menu_order, seed.title, 1
FROM content_menu_seed seed
LEFT JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE (seed.parent_name = 'ROOT' OR parent.id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

-- A second pass inserts descendants whose parent was created by the first pass.
INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM content_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.parent_name <> 'ROOT'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

-- A third pass inserts button descendants after their resource menus exist.
INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM content_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.parent_name <> 'ROOT'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

UPDATE az_menu menu
JOIN content_menu_seed seed ON seed.name = menu.name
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

SET @content_manager_role_id := (
    SELECT id FROM az_role WHERE code = 'content:manager' AND del = 0 LIMIT 1
);
SET @default_admin_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'admin' AND del = 0 LIMIT 1
);

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, @content_manager_role_id, menu.id
FROM az_menu menu
JOIN content_menu_seed seed ON seed.name = menu.name
WHERE menu.del = 0
  AND @content_manager_role_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id = @content_manager_role_id
        AND binding.menu_id = menu.id
        AND binding.del = 0
  );

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, @default_admin_user_id, @content_manager_role_id
WHERE @default_admin_user_id IS NOT NULL
  AND @content_manager_role_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user_role binding
      WHERE binding.user_id = @default_admin_user_id
        AND binding.role_id = @content_manager_role_id
        AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS content_i18n_seed;
CREATE TEMPORARY TABLE content_i18n_seed (
    message_key varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    locale varchar(20) NOT NULL,
    i18n_value text NOT NULL,
    PRIMARY KEY (message_key, locale)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO content_i18n_seed (message_key, locale, i18n_value)
VALUES
    ('menu.content.title', 'en-US', 'Content'),
    ('menu.content.title', 'zh-CN', '内容管理'),
    ('menu.content.banner.title', 'en-US', 'Banners'),
    ('menu.content.banner.title', 'zh-CN', 'Banner 管理'),
    ('menu.content.news.title', 'en-US', 'News'),
    ('menu.content.news.title', 'zh-CN', '新闻管理'),
    ('menu.content.announcement.title', 'en-US', 'Announcements'),
    ('menu.content.announcement.title', 'zh-CN', '公告管理'),
    ('menu.content.aboutUs.title', 'en-US', 'About Us'),
    ('menu.content.aboutUs.title', 'zh-CN', '关于我们'),
    ('menu.content.create', 'en-US', 'Create'),
    ('menu.content.create', 'zh-CN', '新建'),
    ('menu.content.update', 'en-US', 'Update'),
    ('menu.content.update', 'zh-CN', '编辑'),
    ('menu.content.enable', 'en-US', 'Enable'),
    ('menu.content.enable', 'zh-CN', '启用'),
    ('menu.content.disable', 'en-US', 'Disable'),
    ('menu.content.disable', 'zh-CN', '禁用'),
    ('menu.content.remove', 'en-US', 'Delete'),
    ('menu.content.remove', 'zh-CN', '删除'),
    ('menu.content.news.viewCount', 'en-US', 'Set view count'),
    ('menu.content.news.viewCount', 'zh-CN', '设置浏览量');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', seed.message_key, seed.locale, seed.i18n_value, UTC_TIMESTAMP(6)
FROM content_i18n_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n message
    WHERE message.message_key = seed.message_key
      AND message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

DROP TEMPORARY TABLE IF EXISTS content_i18n_seed;
DROP TEMPORARY TABLE IF EXISTS content_menu_seed;
DROP TEMPORARY TABLE IF EXISTS content_permission_seed;
CREATE TEMPORARY TABLE customer_support_permission_seed (
    code varchar(255) NOT NULL,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(255) NOT NULL,
    public_access tinyint NOT NULL,
    PRIMARY KEY (code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_support_permission_seed
    (code, target_identifier, target_qualifier, public_access)
VALUES
    ('POST:/setting/customer-support/query',
     '/setting/customer-support/query', 'POST', 0),
    ('POST:/setting/customer-support/update',
     '/setting/customer-support/update', 'POST', 0),
    ('POST:/content/customer-support',
     '/content/customer-support', 'POST', 1);

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, seed.public_access, 1
FROM customer_support_permission_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM az_permission permission WHERE permission.code = seed.code
);

UPDATE az_permission permission
JOIN customer_support_permission_seed seed ON seed.code = permission.code
SET permission.del = 0,
    permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = seed.target_qualifier,
    permission.public_access = seed.public_access,
    permission.built_in = 1,
    permission.update_time = UTC_TIMESTAMP(6);

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM az_role role
JOIN az_permission permission
  ON permission.code IN (
      'POST:/setting/customer-support/query',
      'POST:/setting/customer-support/update'
  )
 AND permission.del = 0
WHERE role.code = 'support:manager'
  AND role.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_role_permission binding
      WHERE binding.role_id = role.id
        AND binding.permission_id = permission.id
        AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS customer_support_menu_seed;
CREATE TEMPORARY TABLE customer_support_menu_seed (
    name varchar(255) NOT NULL,
    parent_name varchar(255) NOT NULL,
    type varchar(16) NOT NULL,
    access_code varchar(255) DEFAULT NULL,
    path varchar(500) DEFAULT NULL,
    component varchar(255) DEFAULT NULL,
    icon varchar(255) DEFAULT NULL,
    keep_alive tinyint(1) NOT NULL DEFAULT 0,
    menu_order int NOT NULL,
    title varchar(255) NOT NULL,
    PRIMARY KEY (name)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_support_menu_seed
    (name, parent_name, type, access_code, path, component, icon, menu_order, title)
VALUES
    ('CustomerSupportSetting', 'System', 'menu', NULL,
     '/system/customer-support', '/setting/customer-support',
     'lucide:headphones', 80, 'menu.system.customerSupport.title'),
    ('CustomerSupportSettingUpdate', 'CustomerSupportSetting', 'button',
     'setting:customer-support:update', NULL, NULL, NULL, 1,
     'menu.system.customerSupport.update');

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM customer_support_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.name = 'CustomerSupportSetting'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM customer_support_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.name = 'CustomerSupportSettingUpdate'
  AND NOT EXISTS (SELECT 1 FROM az_menu menu WHERE menu.name = seed.name);

UPDATE az_menu menu
JOIN customer_support_menu_seed seed ON seed.name = menu.name
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
SET menu.del = 0,
    menu.pid = parent.id,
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
    menu.update_time = UTC_TIMESTAMP(6);

SET @support_manager_role_id := (
    SELECT id FROM az_role WHERE code = 'support:manager' AND del = 0 LIMIT 1
);
SET @default_admin_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'admin' AND del = 0 LIMIT 1
);

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, @support_manager_role_id, menu.id
FROM az_menu menu
WHERE menu.del = 0
  AND menu.name IN ('System', 'CustomerSupportSetting', 'CustomerSupportSettingUpdate')
  AND @support_manager_role_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id = @support_manager_role_id
        AND binding.menu_id = menu.id
        AND binding.del = 0
  );

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, @default_admin_user_id, @support_manager_role_id
WHERE @default_admin_user_id IS NOT NULL
  AND @support_manager_role_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user_role binding
      WHERE binding.user_id = @default_admin_user_id
        AND binding.role_id = @support_manager_role_id
        AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS customer_support_i18n_seed;
CREATE TEMPORARY TABLE customer_support_i18n_seed (
    message_key varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    locale varchar(20) NOT NULL,
    i18n_value text NOT NULL,
    PRIMARY KEY (message_key, locale)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO customer_support_i18n_seed (message_key, locale, i18n_value)
VALUES
    ('menu.system.customerSupport.title', 'en-US', 'Customer Support'),
    ('menu.system.customerSupport.title', 'zh-CN', '客户支持设置'),
    ('menu.system.customerSupport.update', 'en-US', 'Update customer support'),
    ('menu.system.customerSupport.update', 'zh-CN', '修改客户支持设置');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', seed.message_key, seed.locale, seed.i18n_value, UTC_TIMESTAMP(6)
FROM customer_support_i18n_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n message
    WHERE message.message_key = seed.message_key
      AND message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

DROP TEMPORARY TABLE IF EXISTS customer_support_i18n_seed;
DROP TEMPORARY TABLE IF EXISTS customer_support_menu_seed;
DROP TEMPORARY TABLE IF EXISTS customer_support_permission_seed;
