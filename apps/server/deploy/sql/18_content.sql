-- 内容管理基础数据与客户支持配置。
-- 依赖先执行 01 至 17。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nv_content_lock (
    name varchar(64) NOT NULL COMMENT '固定锁名称，用于串行化同一内容规则下的并发操作',
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='内容规则并发校验使用的固定行锁';

INSERT INTO nv_content_lock (name)
VALUES ('BANNER_ENABLE')
ON DUPLICATE KEY UPDATE name = VALUES(name);

DELETE FROM nv_content_lock
WHERE name = 'ANNOUNCEMENT_ENABLE';

CREATE TABLE IF NOT EXISTS nv_banner (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 表示有效，1 表示已删除',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    image_object_key varchar(500) NOT NULL COMMENT '托管图片的稳定对象键，业务记录不存储展示 URL',
    sort int NOT NULL DEFAULT 0 COMMENT '轮播展示顺序，数值越小越靠前，同值按主键排序',
    enabled tinyint NOT NULL DEFAULT 0 COMMENT '是否启用；仅启用内容可进入客户侧可见内容集合。0 表示否或停用，1 表示是或启用',
    PRIMARY KEY (id),
    KEY idx_banner_enabled_order (enabled, del, sort, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户轮播图片、展示顺序和启用状态';

CREATE TABLE IF NOT EXISTS nv_news (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 表示有效，1 表示已删除',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    cover_image_object_key varchar(500) NOT NULL COMMENT '新闻封面的托管图片对象键',
    publication_time datetime(6) NOT NULL COMMENT '新闻发布时间，使用 UTC 时间点',
    view_count bigint NOT NULL DEFAULT 0 COMMENT '新闻累计浏览次数，可由管理员指定非负值',
    enabled tinyint NOT NULL DEFAULT 0 COMMENT '是否启用；仅启用内容可进入客户侧可见内容集合。0 表示否或停用，1 表示是或启用',
    PRIMARY KEY (id),
    KEY idx_news_enabled_publication (enabled, del, publication_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='新闻封面、发布时点、浏览量和启用状态';

CREATE TABLE IF NOT EXISTS nv_news_variant (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    news_id bigint NOT NULL COMMENT '所属新闻主键',
    locale varchar(20) NOT NULL COMMENT '内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语',
    title varchar(255) NOT NULL COMMENT '当前语言的内容标题',
    body mediumtext NOT NULL COMMENT '按校验通过的原文存储的富文本 HTML；图片以 data-object-key 保存稳定身份，不存储展示 src',
    PRIMARY KEY (id),
    UNIQUE KEY uk_news_variant_locale (news_id, locale),
    KEY idx_news_variant_title (title)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='新闻所属的多语言标题与正文，无独立生命周期';

CREATE TABLE IF NOT EXISTS nv_announcement (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 表示有效，1 表示已删除',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    enabled tinyint NOT NULL DEFAULT 0 COMMENT '是否启用；仅启用内容可进入客户侧可见内容集合。0 表示否或停用，1 表示是或启用',
    published_at datetime(6) DEFAULT NULL COMMENT '最近一次启用公告的 UTC 时间点；从未启用为 NULL，不等同于创建或编辑时间',
    scope varchar(32) NOT NULL COMMENT '公告受众：ALL_CUSTOMERS 全部客户、SPECIFIC_CUSTOMERS 指定客户集合',
    PRIMARY KEY (id),
    KEY idx_announcement_scope_enabled (
        scope, enabled, del, published_at, id
    ),
    CONSTRAINT ck_announcement_scope CHECK (
        scope IN ('ALL_CUSTOMERS', 'SPECIFIC_CUSTOMERS')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告受众范围、启用状态及最近发布时间';

CREATE TABLE IF NOT EXISTS nv_announcement_variant (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    announcement_id bigint NOT NULL COMMENT '所属公告主键',
    locale varchar(20) NOT NULL COMMENT '内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语',
    title varchar(255) NOT NULL COMMENT '当前语言的内容标题',
    body mediumtext NOT NULL COMMENT '按校验通过的原文存储的富文本 HTML；图片以 data-object-key 保存稳定身份，不存储展示 src',
    PRIMARY KEY (id),
    UNIQUE KEY uk_announcement_variant_locale (announcement_id, locale)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告所属的多语言标题与正文，无独立生命周期';

CREATE TABLE IF NOT EXISTS nv_announcement_recipient (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    announcement_id bigint NOT NULL COMMENT '所属公告主键',
    customer_id bigint NOT NULL COMMENT '客户主键，与 RBAC 用户主键不同',
    PRIMARY KEY (id),
    UNIQUE KEY uk_announcement_recipient (announcement_id, customer_id),
    KEY idx_announcement_recipient_customer (customer_id, announcement_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='定向公告与指定客户收件人的归属关系';

CREATE TABLE IF NOT EXISTS nv_about_us_variant (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键',
    locale varchar(20) NOT NULL COMMENT '内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语',
    body mediumtext NOT NULL COMMENT '按校验通过的原文存储的富文本 HTML；图片以 data-object-key 保存稳定身份，不存储展示 src',
    PRIMARY KEY (id),
    UNIQUE KEY uk_about_us_variant_locale (locale)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='关于我们单例内容的各语言正文，无独立生命周期';

ALTER TABLE nv_setting_log
    MODIFY COLUMN old_value varchar(4000) DEFAULT NULL COMMENT '变更前规范值；首次创建尚不存在的配置时为 NULL',
    MODIFY COLUMN new_value varchar(4000) DEFAULT NULL COMMENT '变更后规范值；删除可选配置时为 NULL';

INSERT INTO nv_setting (name, value)
SELECT 'SUPPORT_HOURS', '10:00 - 22:00'
WHERE NOT EXISTS (
    SELECT 1 FROM nv_setting WHERE name = 'SUPPORT_HOURS'
);

DROP TEMPORARY TABLE IF EXISTS customer_support_permission_seed;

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

-- 第二轮插入父菜单已在首轮创建的下级菜单。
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

-- 第三轮在资源菜单存在后插入下级按钮。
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
