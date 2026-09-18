-- S3 托管图片生命周期与管理资源。
-- 依赖先执行 01 至 09。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS sys_image (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '托管图片记录主键',
    del tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 表示有效，1 表示已删除',
    create_time datetime(6) NOT NULL COMMENT '记录创建时间，使用 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空',
    object_key varchar(500) NOT NULL COMMENT '图片在 S3 中的稳定对象键',
    content_type varchar(100) NOT NULL COMMENT '上传声明的媒体类型，完成上传时须与对象元数据匹配',
    content_length bigint NOT NULL COMMENT '上传声明的文件大小，单位为字节，完成上传时须与对象实际大小一致',
    status varchar(16) NOT NULL COMMENT '上传状态：PENDING 待确认、READY 已确认可被业务引用',
    expires_at datetime(6) DEFAULT NULL COMMENT '待确认上传记录的 UTC 过期时间；上传确认后为 NULL，不等同于上传签名到期时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_object_key (object_key),
    KEY idx_status_create_time (status, create_time),
    KEY idx_pending_expiry (status, expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='托管图片对象身份和上传生命周期';

ALTER TABLE sys_admin
    MODIFY COLUMN avatar varchar(500) DEFAULT NULL COMMENT '可选头像的托管图片 S3 对象键；NULL 表示未设置';
ALTER TABLE nv_customer
    MODIFY COLUMN avatar varchar(500) DEFAULT NULL COMMENT '可选头像的托管图片对象键；未设置时为空';
UPDATE sys_admin SET avatar = NULL WHERE avatar LIKE 'http://%' OR avatar LIKE 'https://%';
UPDATE nv_customer SET avatar = NULL WHERE avatar LIKE 'http://%' OR avatar LIKE 'https://%';

UPDATE az_role
SET del = 0,
    name = '托管图片管理',
    remark = '查看和删除托管图片',
    built_in = 1,
    update_time = UTC_TIMESTAMP(6)
WHERE code = 'image:manager';

INSERT INTO az_role (del, create_time, update_time, code, name, remark, built_in)
SELECT 0, UTC_TIMESTAMP(6), NULL, 'image:manager', '托管图片管理',
       '查看和删除托管图片', 1
WHERE NOT EXISTS (SELECT 1 FROM az_role WHERE code = 'image:manager');

DROP TEMPORARY TABLE IF EXISTS image_permission_seed;
CREATE TEMPORARY TABLE image_permission_seed (
    code varchar(255) NOT NULL,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(255) NOT NULL,
    PRIMARY KEY (code)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO image_permission_seed (code, target_identifier, target_qualifier)
VALUES
    ('POST:/image/presign', '/image/presign', 'POST'),
    ('POST:/image/finalize', '/image/finalize', 'POST'),
    ('POST:/image/page', '/image/page', 'POST'),
    ('POST:/image/remove/{id}', '/image/remove/{id}', 'POST');

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, 0, 1
FROM image_permission_seed seed
WHERE NOT EXISTS (SELECT 1 FROM az_permission current_permission WHERE current_permission.code = seed.code);

UPDATE az_permission permission
JOIN image_permission_seed seed ON seed.code = permission.code
SET permission.del = 0,
    permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = seed.target_qualifier,
    permission.public_access = 0,
    permission.built_in = 1,
    permission.update_time = UTC_TIMESTAMP(6);

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM az_role role
JOIN az_permission permission
  ON permission.code IN ('POST:/image/presign', 'POST:/image/finalize')
 AND permission.del = 0
WHERE role.code IN ('admin', 'customer')
  AND role.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_role_permission binding
      WHERE binding.role_id = role.id
        AND binding.permission_id = permission.id
        AND binding.del = 0
  );

INSERT INTO az_role_permission (del, create_time, update_time, role_id, permission_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM az_role role
JOIN az_permission permission
  ON permission.code IN ('POST:/image/page', 'POST:/image/remove/{id}')
 AND permission.del = 0
WHERE role.code = 'image:manager'
  AND role.del = 0
  AND NOT EXISTS (
      SELECT 1 FROM az_role_permission binding
      WHERE binding.role_id = role.id
        AND binding.permission_id = permission.id
        AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS image_menu_seed;
CREATE TEMPORARY TABLE image_menu_seed (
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

INSERT INTO image_menu_seed
    (name, parent_name, type, access_code, path, component, icon, menu_order, title)
VALUES
    ('Image', 'System', 'menu', NULL, '/system/image', '/system/image/index', 'lucide:image', 60,
     'menu.system.image.title'),
    ('ImageRemove', 'Image', 'button', 'system:image:remove', NULL, NULL, NULL, 1,
     'menu.system.image.remove');

UPDATE image_menu_seed
SET keep_alive = 1
WHERE name = 'Image';

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM image_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.name = 'Image'
  AND NOT EXISTS (SELECT 1 FROM az_menu current_menu WHERE current_menu.name = seed.name);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name, path,
    component, affix_tab, hide_in_menu, keep_alive, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, parent.id, seed.type, 1, seed.access_code,
       seed.name, seed.path, seed.component, 0, 0, seed.keep_alive, seed.icon,
       seed.menu_order, seed.title, 1
FROM image_menu_seed seed
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
WHERE seed.name = 'ImageRemove'
  AND NOT EXISTS (SELECT 1 FROM az_menu current_menu WHERE current_menu.name = seed.name);

UPDATE az_menu current_menu
JOIN image_menu_seed seed ON seed.name = current_menu.name
JOIN az_menu parent ON parent.name = seed.parent_name AND parent.del = 0
SET current_menu.del = 0,
    current_menu.pid = parent.id,
    current_menu.type = seed.type,
    current_menu.status = 1,
    current_menu.access_code = seed.access_code,
    current_menu.path = seed.path,
    current_menu.component = seed.component,
    current_menu.keep_alive = seed.keep_alive,
    current_menu.icon = seed.icon,
    current_menu.`order` = seed.menu_order,
    current_menu.title = seed.title,
    current_menu.built_in = 1,
    current_menu.update_time = UTC_TIMESTAMP(6);

SET @image_manager_role_id := (
    SELECT id FROM az_role WHERE code = 'image:manager' AND del = 0 LIMIT 1
);

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, @image_manager_role_id, menu.id
FROM az_menu menu
WHERE menu.del = 0
  AND menu.name IN ('System', 'Image', 'ImageRemove')
  AND @image_manager_role_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_role_menu binding
      WHERE binding.role_id = @image_manager_role_id
        AND binding.menu_id = menu.id
        AND binding.del = 0
  );

DROP TEMPORARY TABLE IF EXISTS image_i18n_seed;
CREATE TEMPORARY TABLE image_i18n_seed (
    message_key varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    locale varchar(20) NOT NULL,
    i18n_value text NOT NULL,
    PRIMARY KEY (message_key, locale)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO image_i18n_seed (message_key, locale, i18n_value)
VALUES
    ('menu.system.image.title', 'en-US', 'Images'),
    ('menu.system.image.title', 'zh-CN', '图片管理'),
    ('menu.system.image.remove', 'en-US', 'Delete image'),
    ('menu.system.image.remove', 'zh-CN', '删除图片');

INSERT INTO sys_i18n (category, message_key, locale, i18n_value, create_time)
SELECT 'admin', seed.message_key, seed.locale, seed.i18n_value, UTC_TIMESTAMP(6)
FROM image_i18n_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM sys_i18n current_message
    WHERE current_message.message_key = seed.message_key
      AND current_message.locale COLLATE utf8mb4_unicode_ci = seed.locale
);

DROP TEMPORARY TABLE IF EXISTS image_i18n_seed;
DROP TEMPORARY TABLE IF EXISTS image_menu_seed;
DROP TEMPORARY TABLE IF EXISTS image_permission_seed;
