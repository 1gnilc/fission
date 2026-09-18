-- 当前结构的中文表、列说明修正；在所有适用的历史结构迁移完成后执行。
-- 仅更新 COMMENT，保留业务数据及其余列属性；执行期间不得并发变更表结构。
-- MySQL DDL 隐式提交；所有目标列先统一预检，DDL 中途失败后可在排除故障后重跑。
-- 此文件保存本次迁移的结构与注释快照；后续契约变更应追加迁移。
SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS migrate_chinese_schema_comments_20260918;
DELIMITER //
CREATE PROCEDURE migrate_chinese_schema_comments_20260918()
SQL SECURITY INVOKER
BEGIN
    DECLARE finished BOOLEAN DEFAULT FALSE;
    DECLARE statement_prepared BOOLEAN DEFAULT FALSE;
    DECLARE target_table VARCHAR(64);
    DECLARE target_comment TEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
    DECLARE actual_comment TEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
    DECLARE column_name_value VARCHAR(64);
    DECLARE column_definition LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
    DECLARE alter_parts LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
    DECLARE problem VARCHAR(255);
    DECLARE error_message VARCHAR(128);
    DECLARE changed_tables INT DEFAULT 0;
    DECLARE table_cursor CURSOR FOR
        SELECT expected.table_name, expected.comment_text, actual.table_comment
        FROM fission_comment_tables_20260918 expected
        JOIN information_schema.tables actual
          ON actual.table_schema = DATABASE() AND actual.table_name = expected.table_name
        ORDER BY expected.table_name;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET finished = TRUE;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        IF statement_prepared THEN
            DEALLOCATE PREPARE fission_comment_ddl;
        END IF;
        SET @fission_comment_ddl_20260918 = NULL;
        DROP TEMPORARY TABLE IF EXISTS fission_comment_columns_20260918;
        DROP TEMPORARY TABLE IF EXISTS fission_comment_tables_20260918;
        RESIGNAL;
    END;

    IF DATABASE() IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'COMMENT migration blocked: select the target database';
    END IF;

    -- 临时快照只描述本版本拥有的永久表；其他应用的表不会被遍历或修改。
    DROP TEMPORARY TABLE IF EXISTS fission_comment_tables_20260918;
    CREATE TEMPORARY TABLE fission_comment_tables_20260918 (
        table_name VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin PRIMARY KEY,
        expected_collation VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin,
        comment_text VARCHAR(2048) NOT NULL
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;
    INSERT INTO fission_comment_tables_20260918 (table_name, expected_collation, comment_text) VALUES
    ('az_role', 'utf8mb4_unicode_ci', 'RBAC 角色定义'),
    ('az_permission', 'utf8mb4_unicode_ci', '访问目标权限定义'),
    ('az_menu', 'utf8mb4_unicode_ci', '前端菜单、导航和可见性配置'),
    ('az_user', 'utf8mb4_unicode_ci', '独立于应用账号资料的 RBAC 全局用户身份'),
    ('az_user_role', 'utf8mb4_unicode_ci', 'RBAC 用户与角色绑定'),
    ('az_role_permission', 'utf8mb4_unicode_ci', '角色与访问目标权限绑定'),
    ('az_role_menu', 'utf8mb4_unicode_ci', '角色与可见菜单绑定'),
    ('sys_admin', 'utf8mb4_unicode_ci', '独立于客户身份的管理员资料与登录凭据'),
    ('sys_i18n', NULL, '按全局消息键和语言存储的动态翻译'),
    ('nv_customer', 'utf8mb4_unicode_ci', '客户身份、访问状态及资金快照'),
    ('nv_team_customer', 'utf8mb4_unicode_ci', '客户在祖先视角下的三级推荐团队关系'),
    ('nv_customer_activity_hour', 'utf8mb4_unicode_ci', '每名客户每个 UTC 小时的持久化活跃事实'),
    ('sys_image', 'utf8mb4_unicode_ci', '托管图片对象身份和上传生命周期'),
    ('nv_setting', 'utf8mb4_unicode_ci', '已注册运行时业务配置的规范值'),
    ('nv_setting_log', 'utf8mb4_unicode_ci', '业务配置变更的前后值及管理员审计记录'),
    ('nv_customer_ledger', 'utf8mb4_unicode_ci', '与客户权威余额快照原子提交的余额变动证据'),
    ('nv_payment_channel', 'utf8mb4_unicode_ci', 'Provider 商户支付通道及当前执行和查询配置'),
    ('nv_deposit_amount_option', 'utf8mb4_unicode_ci', '可选充值本金及其赠金配置'),
    ('nv_deposit', 'utf8mb4_unicode_ci', '客户充值请求与累计入账事实'),
    ('nv_payment_transaction', 'utf8mb4_unicode_ci', '一次代收交易或一次代付尝试的执行快照与审计'),
    ('nv_payment_sub_transaction', 'utf8mb4_unicode_ci', '交易下已接受的独立支付结果证据'),
    ('nv_provider_callback_log', 'utf8mb4_unicode_ci', '每次 Provider 回调投递的处理与脱敏报文审计'),
    ('nv_referral_tier', 'utf8mb4_unicode_ci', '黄金、铂金、钻石三档固定推荐奖励规则；普通档位为隐式默认'),
    ('nv_payment_bank', 'utf8mb4_unicode_ci', '多个 Provider 共享的支付银行身份'),
    ('nv_payment_provider_bank_code', 'utf8mb4_unicode_ci', '支付银行在各 Provider 下的路由代码'),
    ('nv_withdrawal_account', 'utf8mb4_unicode_ci', '客户保存的唯一提现账户；客户首次绑定，管理员可替换'),
    ('nv_withdrawal_amount_option', 'utf8mb4_unicode_ci', '客户可选的预定义整数 NGN 提现金额'),
    ('nv_withdrawal', 'utf8mb4_unicode_ci', '客户提现请求、冻结金额及可受控审计变更的收款资料'),
    ('nv_withdrawal_recipient_change_log', 'utf8mb4_unicode_ci', '每次被接受的提现收款人变更及完整前后值证据'),
    ('nv_content_lock', 'utf8mb4_unicode_ci', '内容规则并发校验使用的固定行锁'),
    ('nv_banner', 'utf8mb4_unicode_ci', '客户轮播图片、展示顺序和启用状态'),
    ('nv_news', 'utf8mb4_unicode_ci', '新闻封面、发布时点、浏览量和启用状态'),
    ('nv_news_variant', 'utf8mb4_unicode_ci', '新闻所属的多语言标题与正文，无独立生命周期'),
    ('nv_announcement', 'utf8mb4_unicode_ci', '公告受众范围、启用状态及最近发布时间'),
    ('nv_announcement_variant', 'utf8mb4_unicode_ci', '公告所属的多语言标题与正文，无独立生命周期'),
    ('nv_announcement_recipient', 'utf8mb4_unicode_ci', '定向公告与指定客户收件人的归属关系'),
    ('nv_about_us_variant', 'utf8mb4_unicode_ci', '关于我们单例内容的各语言正文，无独立生命周期'),
    ('nv_product_category', 'utf8mb4_unicode_ci', '收益产品分类'),
    ('nv_product', 'utf8mb4_unicode_ci', '收益产品配置；已使用产品的本金、周期和默认收益率由业务限制修改'),
    ('nv_customer_product_order', 'utf8mb4_unicode_ci', '客户收益产品订单及累计收益快照；本金不可转出'),
    ('nv_customer_product_ledger', 'utf8mb4_unicode_ci', '订单本金转入、工作收益及收益转出的业务证据，关系由应用维护');

    -- expected_collation 为空的文本列继承实际排序规则：sys_i18n 的建表语句未指定表级 COLLATE。
    -- 默认值使用 information_schema 的规范形式；SQL NULL 与空字符串分别保存。
    DROP TEMPORARY TABLE IF EXISTS fission_comment_columns_20260918;
    CREATE TEMPORARY TABLE fission_comment_columns_20260918 (
        table_name VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
        column_name VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
        expected_type VARCHAR(100) NOT NULL,
        expected_nullable VARCHAR(3) NOT NULL,
        expected_default VARCHAR(4000),
        expected_extra VARCHAR(64) NOT NULL,
        expected_charset VARCHAR(64),
        expected_collation VARCHAR(64),
        comment_text VARCHAR(1024) NOT NULL,
        PRIMARY KEY (table_name, column_name)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;
    INSERT INTO fission_comment_columns_20260918
        (table_name, column_name, expected_type, expected_nullable, expected_default,
         expected_extra, expected_charset, expected_collation, comment_text) VALUES
    ('az_role', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '角色记录主键'),
    ('az_role', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('az_role', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('az_role', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未记录更新时可为空'),
    ('az_role', 'code', 'varchar(320)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '角色稳定标识码'),
    ('az_role', 'name', 'varchar(255)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '角色显示名称'),
    ('az_role', 'remark', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选的管理备注'),
    ('az_role', 'built_in', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否为系统维护的内置角色：0 否、1 是'),
    ('az_permission', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '权限记录主键'),
    ('az_permission', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('az_permission', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('az_permission', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未记录更新时可为空'),
    ('az_permission', 'code', 'varchar(320)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '权限的稳定标识码'),
    ('az_permission', 'name', 'varchar(255)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '权限显示名称'),
    ('az_permission', 'target_identifier', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '受保护访问目标标识，例如后端请求路径；可为 NULL'),
    ('az_permission', 'target_qualifier', 'varchar(100)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '目标限定符，例如 HTTP 方法；NULL 表示不限定变体'),
    ('az_permission', 'remark', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选的管理备注'),
    ('az_permission', 'public_access', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否允许无需角色绑定的公开访问：0 否、1 是；不授予菜单可见性'),
    ('az_permission', 'built_in', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否为系统维护的内置权限：0 否、1 是'),
    ('az_menu', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '菜单记录主键'),
    ('az_menu', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('az_menu', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('az_menu', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未记录更新时可为空'),
    ('az_menu', 'pid', 'bigint', 'NO', '0', '', NULL, NULL, '父菜单主键，0 表示根节点'),
    ('az_menu', 'type', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '菜单类型：catalog 目录、menu 页面、embedded 内嵌、link 外链、button 按钮；创建后不可变'),
    ('az_menu', 'status', 'tinyint(1)', 'NO', '1', '', NULL, NULL, '菜单是否启用：0 停用、1 启用；停用时不参与可见导航'),
    ('az_menu', 'access_code', 'varchar(320)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '菜单操作的前端访问码，控制可见性；NULL 表示未配置，不替代后端目标权限'),
    ('az_menu', 'name', 'varchar(320)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '唯一前端路由名称，用于路由身份和页面缓存标识'),
    ('az_menu', 'path', 'varchar(560)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '前端路由路径；页面、内嵌和外链菜单需要提供，可空'),
    ('az_menu', 'component', 'varchar(255)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '页面映射所使用的前端组件路径；可为 NULL'),
    ('az_menu', 'redirect', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选的导航重定向路径'),
    ('az_menu', 'active_path', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '打开该路由时需要高亮的菜单路径；可为 NULL'),
    ('az_menu', 'affix_tab', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否将该路由固定在标签栏。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'affix_tab_order', 'int', 'YES', NULL, '', NULL, NULL, '固定标签页的排序值；可为 NULL'),
    ('az_menu', 'badge', 'varchar(100)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '菜单徽标显示文本；可为 NULL'),
    ('az_menu', 'badge_type', 'varchar(16)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '菜单徽标的显示类型；可为 NULL'),
    ('az_menu', 'badge_variants', 'varchar(32)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '菜单徽标的视觉样式标识；可为 NULL'),
    ('az_menu', 'full_path_key', 'tinyint(1)', 'NO', '1', '', NULL, NULL, '是否以包含查询参数的完整路径区分标签页。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'hide_children_in_menu', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否在菜单导航中隐藏子级。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'hide_in_breadcrumb', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否在面包屑导航中隐藏该项。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'hide_in_menu', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否在菜单导航中隐藏该项。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'hide_in_tab', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否在标签栏中隐藏该项。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'icon', 'varchar(255)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '菜单显示的图标标识；可为 NULL'),
    ('az_menu', 'iframe_src', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '内嵌页面的 HTTP 或 HTTPS 地址；可为 NULL'),
    ('az_menu', 'keep_alive', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否缓存对应页面实例。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'link', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '外链菜单目标的 HTTP 或 HTTPS 地址；可为 NULL'),
    ('az_menu', 'max_num_of_open_tab', 'int', 'YES', NULL, '', NULL, NULL, '同一路由名称允许同时打开的标签页数量上限；可为 NULL'),
    ('az_menu', 'no_basic_layout', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否跳过前端基础布局。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'open_in_new_window', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否在新窗口打开目标。0 表示否或停用，1 表示是或启用'),
    ('az_menu', 'order', 'int', 'NO', '999', '', NULL, NULL, '菜单显示排序值，数值越小越靠前'),
    ('az_menu', 'query', 'json', 'YES', NULL, '', NULL, NULL, '导航附带的 JSON 查询参数对象；NULL 表示未配置'),
    ('az_menu', 'title', 'varchar(255)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '菜单显示标题，可使用对应的本地化消息键'),
    ('az_menu', 'built_in', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否为系统维护的内置菜单：0 否、1 是'),
    ('az_user', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, 'RBAC 全局用户主键，与管理员或客户资料主键区分'),
    ('az_user', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('az_user', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('az_user', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未记录更新时可为空'),
    ('az_user_role', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录的数据库主键'),
    ('az_user_role', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('az_user_role', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('az_user_role', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未记录更新时可为空'),
    ('az_user_role', 'user_id', 'bigint', 'NO', NULL, '', NULL, NULL, '关联的 RBAC 全局用户主键 az_user.id'),
    ('az_user_role', 'role_id', 'bigint', 'NO', NULL, '', NULL, NULL, '关联角色主键 az_role.id'),
    ('az_role_permission', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录的数据库主键'),
    ('az_role_permission', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('az_role_permission', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('az_role_permission', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未记录更新时可为空'),
    ('az_role_permission', 'role_id', 'bigint', 'NO', NULL, '', NULL, NULL, '关联角色主键 az_role.id'),
    ('az_role_permission', 'permission_id', 'bigint', 'NO', NULL, '', NULL, NULL, '关联访问目标权限主键 az_permission.id'),
    ('az_role_menu', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录的数据库主键'),
    ('az_role_menu', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('az_role_menu', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('az_role_menu', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未记录更新时可为空'),
    ('az_role_menu', 'role_id', 'bigint', 'NO', NULL, '', NULL, NULL, '关联角色主键 az_role.id'),
    ('az_role_menu', 'menu_id', 'bigint', 'NO', NULL, '', NULL, NULL, '关联菜单主键 az_menu.id'),
    ('sys_admin', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '管理员资料主键 sys_admin.id'),
    ('sys_admin', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('sys_admin', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('sys_admin', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('sys_admin', 'user_id', 'bigint', 'NO', NULL, '', NULL, NULL, '对应的 RBAC 全局用户主键 az_user.id'),
    ('sys_admin', 'username', 'varchar(320)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '管理员登录用户名'),
    ('sys_admin', 'password', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '管理员登录密码的 BCrypt 哈希'),
    ('sys_admin', 'nickname', 'varchar(255)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '展示昵称'),
    ('sys_admin', 'avatar', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选头像的托管图片 S3 对象键；NULL 表示未设置'),
    ('sys_admin', 'description', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选的管理员说明'),
    ('sys_admin', 'home_path', 'varchar(500)', 'NO', '/dashboard', '', 'utf8mb4', 'utf8mb4_unicode_ci', '管理员登录后的默认首页路径，默认为 /dashboard'),
    ('sys_admin', 'status', 'tinyint(1)', 'NO', '1', '', NULL, NULL, '管理员账户启用状态：0 停用、1 启用'),
    ('sys_i18n', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '单语言翻译记录主键'),
    ('sys_i18n', 'category', 'varchar(64)', 'NO', NULL, '', 'utf8mb4', NULL, '消息分类：default 或 admin；分类限定语言包范围，不改变消息键身份'),
    ('sys_i18n', 'message_key', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_bin', '全局消息键，大小写敏感；与语言组合唯一，不按分类区分'),
    ('sys_i18n', 'locale', 'varchar(20)', 'NO', NULL, '', 'utf8mb4', NULL, '动态翻译语言代码：zh-CN 或 en-US'),
    ('sys_i18n', 'i18n_value', 'text', 'NO', NULL, '', 'utf8mb4', NULL, '消息键在指定语言下的翻译原文'),
    ('sys_i18n', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('sys_i18n', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_customer', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '客户资料主键 nv_customer.id'),
    ('nv_customer', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('nv_customer', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_customer', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_customer', 'user_id', 'bigint', 'NO', NULL, '', NULL, NULL, '对应的 RBAC 全局用户主键 az_user.id'),
    ('nv_customer', 'dial_code', 'varchar(3)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '国家电话区号，不含加号；与本地手机号共同确定客户身份'),
    ('nv_customer', 'phone', 'varchar(15)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '仅数字的本地手机号，与国家电话区号共同唯一确定客户身份，校验后按原值保存'),
    ('nv_customer', 'password', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '登录密码的 BCrypt 哈希，不存储或返回明文'),
    ('nv_customer', 'payment_password', 'varchar(100)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '六位支付密码的 BCrypt 哈希；NULL 表示尚未设置'),
    ('nv_customer', 'nickname', 'varchar(255)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '展示昵称'),
    ('nv_customer', 'avatar', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选头像的托管图片对象键；未设置时为空'),
    ('nv_customer', 'email', 'varchar(255)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选邮箱，未设置时为空'),
    ('nv_customer', 'status', 'tinyint(1)', 'NO', '1', '', NULL, NULL, '客户访问状态：0 停用、1 启用；独立于统计分类和已存在资金处理'),
    ('nv_customer', 'real_customer', 'tinyint(1)', 'NO', '1', '', NULL, NULL, '当前是否计入真实客户运营统计：0 否、1 是；不改变访问权限或资金资格'),
    ('nv_customer', 'balance', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '客户可用余额的权威快照，单位 NGN、两位小数，余额变化与流水证据原子提交'),
    ('nv_customer', 'daily_earning_rate_override', 'decimal(5,2)', 'YES', NULL, '', NULL, NULL, '客户日收益率覆盖值，单位百分比、两位小数，范围 0.01 至 100.00；NULL 采用产品值，仅影响之后收益'),
    ('nv_customer', 'deposit_total', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '累计成功充值的平台入账金额，单位 NGN、两位小数，不含赠金和推荐奖励；原始正数付款舍入为零时不增加此值'),
    ('nv_customer', 'withdraw_total', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '累计已支付提现的申请全额，单位 NGN、两位小数且为整数；包含手续费，失败或拒绝不计入'),
    ('nv_customer', 'qualified_count', 'bigint', 'NO', '0', '', NULL, NULL, '已获得首次充值资格的直接推荐人数，每名直接推荐客户最多计入一次，不受真实客户统计分类影响'),
    ('nv_customer', 'ever_deposited', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否至少有一笔已支付充值：0 否、1 是；原始正数付款舍入为零也可成立'),
    ('nv_customer', 'ever_purchased_product', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否曾成功购买收益产品：0 否、1 是；一经成立永久取得提现资格，订单到期不撤销'),
    ('nv_customer', 'referral_tier', 'varchar(16)', 'NO', 'REGULAR', '', 'utf8mb4', 'utf8mb4_unicode_ci', '当前推荐奖励档位：REGULAR、GOLD、PLATINUM 或 DIAMOND，与 L1 至 L3 推荐层级不同'),
    ('nv_customer', 'auto_tier', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '是否自动晋级推荐档位：0 否、1 是；手工设档后关闭，重启按有效直推人数补足且不降级'),
    ('nv_customer', 'invitation_code', 'char(6)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '不可变的六位数字邀请码，保留前导零，000000 不可用'),
    ('nv_customer', 'referrer_id', 'bigint', 'YES', NULL, '', NULL, NULL, '不可变的直接邀请客户主键 nv_customer.id；顶层客户为 NULL'),
    ('nv_customer', 'reg_ip', 'varchar(45)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '注册时解析到的客户端 IP'),
    ('nv_customer', 'reg_country_code', 'varchar(16)', 'NO', 'unknown', '', 'utf8mb4', 'utf8mb4_unicode_ci', '注册 IP 对应的两位国家或地区代码，无法解析时为 unknown'),
    ('nv_customer', 'reg_region', 'varchar(255)', 'NO', 'unknown', '', 'utf8mb4', 'utf8mb4_unicode_ci', '注册 IP 对应的地区，无法解析时为 unknown'),
    ('nv_customer', 'reg_city', 'varchar(255)', 'NO', 'unknown', '', 'utf8mb4', 'utf8mb4_unicode_ci', '注册 IP 对应的城市，无法解析时为 unknown'),
    ('nv_customer', 'active_ip', 'varchar(45)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '最近一次离线转在线时解析到的客户端 IP；尚未记录活动时为空'),
    ('nv_customer', 'active_country_code', 'varchar(16)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '最近活跃 IP 对应的两位国家或地区代码；尚未记录活动时为空，记录后无法解析时为 unknown'),
    ('nv_customer', 'active_region', 'varchar(255)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '最近活跃 IP 对应的地区；尚未记录活动时为空，记录后无法解析时为 unknown'),
    ('nv_customer', 'active_city', 'varchar(255)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '最近活跃 IP 对应的城市；尚未记录活动时为空，记录后无法解析时为 unknown'),
    ('nv_team_customer', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_team_customer', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_team_customer', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '观察此推荐关系的祖先客户主键 nv_customer.id'),
    ('nv_team_customer', 'team_customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '该祖先下的团队成员客户主键 nv_customer.id'),
    ('nv_team_customer', 'level', 'tinyint', 'NO', NULL, '', NULL, NULL, '团队成员相对祖先的推荐层级：1、2、3'),
    ('nv_team_customer', 'qualified', 'tinyint(1)', 'NO', '0', '', NULL, NULL, 'L1 直接推荐是否已取得首次充值资格：0 否、1 是；L2 和 L3 不参与该资格'),
    ('nv_customer_activity_hour', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_customer_activity_hour', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '首次记录该客户在此小时内活跃事实的 UTC 时间点'),
    ('nv_customer_activity_hour', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '客户主键，与 RBAC 用户主键不同'),
    ('nv_customer_activity_hour', 'active_hour', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '发生客户活动的 UTC 整点；同一客户同一小时至多一条'),
    ('sys_image', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '托管图片记录主键'),
    ('sys_image', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('sys_image', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('sys_image', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('sys_image', 'object_key', 'varchar(500)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '图片在 S3 中的稳定对象键'),
    ('sys_image', 'content_type', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '上传声明的媒体类型，完成上传时须与对象元数据匹配'),
    ('sys_image', 'content_length', 'bigint', 'NO', NULL, '', NULL, NULL, '上传声明的文件大小，单位为字节，完成上传时须与对象实际大小一致'),
    ('sys_image', 'status', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '上传状态：PENDING 待确认、READY 已确认可被业务引用'),
    ('sys_image', 'expires_at', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '待确认上传记录的 UTC 过期时间；上传确认后为 NULL，不等同于上传签名到期时间'),
    ('nv_setting', 'name', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '后端注册的唯一大写配置名称，作为持久化主键'),
    ('nv_setting', 'value', 'varchar(4000)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '配置对应的规范字符串值'),
    ('nv_setting_log', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '配置变更审计主键'),
    ('nv_setting_log', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_setting_log', 'name', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '配置的唯一注册名称'),
    ('nv_setting_log', 'old_value', 'varchar(4000)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更前规范值；首次创建尚不存在的配置时为 NULL'),
    ('nv_setting_log', 'new_value', 'varchar(4000)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更后规范值；删除可选配置时为 NULL'),
    ('nv_setting_log', 'admin_id', 'bigint', 'NO', NULL, '', NULL, NULL, '执行变更的管理员资料主键 sys_admin.id'),
    ('nv_customer_ledger', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '客户余额流水 ID'),
    ('nv_customer_ledger', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '余额变动证据创建的 UTC 时间点'),
    ('nv_customer_ledger', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '发生余额变化的客户主键 nv_customer.id'),
    ('nv_customer_ledger', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '本次余额变化的正数金额，单位 NGN、两位小数；加减方向由业务类型确定'),
    ('nv_customer_ledger', 'direction', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '余额变动方向：INCOME 增加、EXPENSE 减少，必须匹配业务类型'),
    ('nv_customer_ledger', 'type', 'varchar(32)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '余额业务类型：COMPANY_REWARD 公司奖励、DEPOSIT 充值、DEPOSIT_GIFT 赠金、WITHDRAWAL_HOLD 提现占用、WITHDRAWAL_RELEASE 返还、PENALTY 罚款、REGISTRATION_GIFT 注册赠金、WORK_EARNING 工作收益、REFERRAL_LEVEL_REWARD 层级奖励、REFERRAL_TIER_REWARD 档位奖励、PRODUCT_PURCHASE 购买产品、PRODUCT_EARNING_TRANSFER 收益转入'),
    ('nv_customer_ledger', 'ref', 'varchar(64)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '业务引用：充值、充值赠金及推荐奖励使用充值 ID；提现使用提现 ID；产品购买和收益转入使用产品流水 ID；注册赠金使用客户 ID；人工奖罚使用随机操作编号，不作为通用幂等键'),
    ('nv_customer_ledger', 'balance_before', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '本次变动前的可用余额快照，单位 NGN、两位小数'),
    ('nv_customer_ledger', 'balance_after', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '本次变动后的可用余额快照，单位 NGN、两位小数，与余额更新原子提交'),
    ('nv_customer_ledger', 'remark', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '该笔余额变动的可选备注'),
    ('nv_payment_channel', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '支付通道 ID'),
    ('nv_payment_channel', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记，零表示有效记录'),
    ('nv_payment_channel', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_payment_channel', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_payment_channel', 'title', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '支付通道展示标题'),
    ('nv_payment_channel', 'provider', 'varchar(32)', 'NO', NULL, '', 'ascii', 'ascii_bin', 'Provider 稳定标识：nekpay、watchpay、suppay、shpay；创建后不可变'),
    ('nv_payment_channel', 'provider_channel_code', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_bin', 'Provider 通道代码，Provider 内唯一且创建后不可变；SHPay 为 NULL'),
    ('nv_payment_channel', 'mch_id', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_bin', 'Provider 分配的商户 ID；SHPay 使用规范正整数文本'),
    ('nv_payment_channel', 'app_id', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_bin', 'SHPay 规范正整数应用 ID，Provider 内唯一且创建后不可变；其他 Provider 为 NULL'),
    ('nv_payment_channel', 'collection_endpoint', 'varchar(512)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_bin', '当前代收发起 HTTPS 地址'),
    ('nv_payment_channel', 'collection_secret', 'varchar(512)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '当前代收签名和验签密钥；不写入对象字符串或普通日志'),
    ('nv_payment_channel', 'transfer_endpoint', 'varchar(512)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_bin', '当前代付发起 HTTPS 地址'),
    ('nv_payment_channel', 'transfer_secret', 'varchar(512)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '当前代付签名和回调验签密钥；不写入对象字符串或普通日志'),
    ('nv_payment_channel', 'collection_order_query_endpoint', 'varchar(512)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_bin', '当前代收订单查询 HTTPS 地址；未配置时为 NULL'),
    ('nv_payment_channel', 'collection_order_query_secret', 'varchar(512)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '代收订单查询独立密钥；对应查询未配置时为 NULL'),
    ('nv_payment_channel', 'transfer_order_query_endpoint', 'varchar(512)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_bin', '当前代付订单查询 HTTPS 地址；未配置时为 NULL'),
    ('nv_payment_channel', 'transfer_order_query_secret', 'varchar(512)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '代付订单查询独立密钥；对应查询未配置时为 NULL'),
    ('nv_payment_channel', 'mch_balance_query_endpoint', 'varchar(512)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_bin', '当前商户余额查询 HTTPS 地址；未配置时为 NULL'),
    ('nv_payment_channel', 'mch_balance_query_secret', 'varchar(512)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '商户余额查询独立密钥；对应查询未配置时为 NULL'),
    ('nv_payment_channel', 'priority', 'int', 'NO', '0', '', NULL, NULL, '当前选项优先级，非负整数且数值越大越靠前；相同值按通道 ID 升序'),
    ('nv_payment_channel', 'enabled', 'tinyint(1)', 'NO', '1', '', NULL, NULL, '是否允许选择通道发起新交易：0 否、1 是；禁用不改变已有交易快照'),
    ('nv_payment_channel', 'available_balance', 'decimal(23,6)', 'YES', NULL, '', NULL, NULL, '最近成功查询的商户可用余额，单位 NGN、最多六位有效小数；尚未成功查询为 NULL，不是客户余额'),
    ('nv_deposit_amount_option', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '充值金额选项 ID'),
    ('nv_deposit_amount_option', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_deposit_amount_option', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_deposit_amount_option', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '可选充值本金，单位 NGN，正数且最多两位有效小数'),
    ('nv_deposit_amount_option', 'gift', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '该金额选项对应的赠金，单位 NGN，非负且最多两位有效小数'),
    ('nv_deposit', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '充值记录 ID'),
    ('nv_deposit', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_deposit', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_deposit', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '所属客户 ID'),
    ('nv_deposit', 'principal', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '充值目标本金快照，单位 NGN、两位小数；作为赠金门槛，不限制实际收款总额'),
    ('nv_deposit', 'gift', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '创建充值时冻结的赠金，单位 NGN、两位小数；累计入账首次达到本金时发放一次'),
    ('nv_deposit', 'paid_amount', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '累计已应用的代收入账金额，单位 NGN、两位小数，不含赠金'),
    ('nv_deposit', 'status', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '充值状态：PENDING 待首次成功付款、PAID 已应用首次成功结果、CANCELLED 发起已关闭；PAID 不表示达到本金'),
    ('nv_deposit', 'paid_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '首次成功代收结果应用的 UTC 时间点；尚未成功时为 NULL'),
    ('nv_payment_transaction', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '支付交易记录 ID'),
    ('nv_payment_transaction', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_payment_transaction', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_payment_transaction', 'type', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '所属业务类型：DEPOSIT 充值、WITHDRAWAL 提现，用于解释 ref_id'),
    ('nv_payment_transaction', 'ref_id', 'bigint', 'NO', NULL, '', NULL, NULL, '所属业务记录主键；DEPOSIT 指 nv_deposit.id，WITHDRAWAL 指 nv_withdrawal.id'),
    ('nv_payment_transaction', 'operation', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', 'Provider 操作：COLLECTION 代收、TRANSFER 代付'),
    ('nv_payment_transaction', 'transaction_no', 'varchar(32)', 'NO', NULL, '', 'ascii', 'ascii_bin', '平台不可变支付交易号；同一次执行的重试必须复用'),
    ('nv_payment_transaction', 'status', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '交易状态：IN_PROGRESS 执行中、COMPLETED 已成功、FAILED 本次失败、CLOSED 发起已关闭；不同于业务请求状态'),
    ('nv_payment_transaction', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '创建时冻结的发起金额，单位 NGN；代收为目标本金、最多两位小数，代付为正整数净额，不随后续实收累计改变'),
    ('nv_payment_transaction', 'initiated_at', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '创建时冻结的发起 UTC 时间点，精确到整秒'),
    ('nv_payment_transaction', 'provider_transaction_no', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', 'Provider 的父交易编号；尚未取得时为 NULL，首次绑定后不得替换为另一编号'),
    ('nv_payment_transaction', 'checkout_url', 'varchar(2048)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '代收收银台地址；代付或尚未取得地址时为 NULL'),
    ('nv_payment_transaction', 'collection_redirect_url', 'varchar(2048)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '代收浏览器返回地址快照；代付为 NULL'),
    ('nv_payment_transaction', 'callback_url', 'varchar(2048)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '创建时冻结的 Provider 后端回调地址'),
    ('nv_payment_transaction', 'payment_channel_id', 'bigint', 'YES', NULL, '', NULL, NULL, '创建交易时选择的支付通道 ID；可为 NULL'),
    ('nv_payment_transaction', 'channel_title', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '创建交易时保存的支付通道标题快照'),
    ('nv_payment_transaction', 'provider', 'varchar(32)', 'YES', NULL, '', 'ascii', 'ascii_bin', 'Provider 快照：nekpay、watchpay、suppay、shpay；允许 NULL'),
    ('nv_payment_transaction', 'provider_channel_code', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', 'Provider 通道代码快照；SHPay 使用应用 ID 时可为 NULL'),
    ('nv_payment_transaction', 'app_id', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', 'Provider 应用 ID 快照，SHPay 使用；其他 Provider 可为 NULL'),
    ('nv_payment_transaction', 'provider_bank_code', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_bin', '创建代付尝试时冻结的 Provider 银行路由代码；代收为 NULL'),
    ('nv_payment_transaction', 'mch_id', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '创建时冻结的 Provider 商户 ID；可为 NULL'),
    ('nv_payment_transaction', 'endpoint', 'varchar(2048)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '创建时冻结的发起地址，不用于当前辅助查询；可为 NULL'),
    ('nv_payment_transaction', 'secret', 'varchar(4000)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '创建时冻结的发起及回调密钥；敏感值，不写入对象字符串或普通日志；可为 NULL'),
    ('nv_payment_transaction', 'completion_source', 'varchar(16)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '最终支付子交易结果的应用来源：PROVIDER 渠道、ADMIN 人工；未应用最终结果时为 NULL，发起阶段失败也可为空'),
    ('nv_payment_transaction', 'completion_admin_id', 'bigint', 'YES', NULL, '', NULL, NULL, '人工应用最终支付子交易结果的管理员对应的 RBAC 用户主键 az_user.id；非人工应用或尚未应用时为 NULL'),
    ('nv_payment_transaction', 'completion_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '首次应用最终支付子交易结果的 UTC 时间点；未应用时为 NULL，发起阶段失败也可为空'),
    ('nv_payment_transaction', 'completion_reason', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '人工应用最终支付子交易结果时记录的原因；Provider 结果、尚未应用或未提供原因时为 NULL'),
    ('nv_payment_transaction', 'error_msg', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '当前执行阶段保存的脱敏错误诊断；无错误时可为 NULL'),
    ('nv_payment_transaction', 'request_data', 'mediumtext', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '最近发起请求的完整原文，外呼前独立事务保存；未保存时为 NULL，含敏感值'),
    ('nv_payment_transaction', 'response_data', 'mediumtext', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '最近发起响应的完整原文，解析验签前独立事务保存；未取得或重试先清空时为 NULL，含敏感值'),
    ('nv_payment_sub_transaction', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '支付子交易记录 ID'),
    ('nv_payment_sub_transaction', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '接受并应用该支付结果的 UTC 时间点'),
    ('nv_payment_sub_transaction', 'transaction_no', 'varchar(32)', 'NO', NULL, '', 'ascii', 'ascii_bin', '所属平台支付交易号'),
    ('nv_payment_sub_transaction', 'payment_type', 'varchar(16)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '代收付款类型：INITIAL 完成父交易、REPEAT 追加入账；代付为 NULL，REPEAT 可先于 INITIAL 投递'),
    ('nv_payment_sub_transaction', 'outcome', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '支付结果：SUCCEEDED 成功、FAILED 失败；代收只记录成功，代付可记录两者'),
    ('nv_payment_sub_transaction', 'payment_no', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_bin', 'Provider 付款级标识，与父交易号不同；人工确认记录为 NULL'),
    ('nv_payment_sub_transaction', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '平台入账或代付金额，单位 NGN、两位小数；代收按原始金额逐笔 HALF_UP 后可为零，代付为正整数'),
    ('nv_payment_sub_transaction', 'provider_amount', 'decimal(23,6)', 'NO', NULL, '', NULL, NULL, '原始支付结果金额，单位 NGN、最多六位有效小数且为正；重复及冲突核对使用此值，代付另要求整数'),
    ('nv_provider_callback_log', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '本次回调投递的独立日志 ID'),
    ('nv_provider_callback_log', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '本次回调处理完成后准备保存日志的 UTC 时间点，不是 HTTP 请求到达时刻'),
    ('nv_provider_callback_log', 'payment_transaction_id', 'bigint', 'NO', NULL, '', NULL, NULL, '路由绑定的支付交易记录 ID'),
    ('nv_provider_callback_log', 'payment_sub_transaction_id', 'bigint', 'YES', NULL, '', NULL, NULL, '本次回调关联的权威支付子交易 ID；未产生或未匹配子交易时为 NULL'),
    ('nv_provider_callback_log', 'transaction_no', 'varchar(32)', 'NO', NULL, '', 'ascii', 'ascii_bin', '路由绑定的平台支付交易号'),
    ('nv_provider_callback_log', 'payload', 'mediumtext', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '已脱敏的回调报文快照，最多六十四 KiB；不应当用作原始验签输入'),
    ('nv_provider_callback_log', 'content_type', 'varchar(191)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '本次请求的 Content-Type 摘要，缺失时可为 NULL'),
    ('nv_provider_callback_log', 'result', 'varchar(32)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '回调处理分类：APPLIED 已应用、RECORDED 仅记录、DUPLICATE 重复、INVALID 无效、CONFLICT 冲突、PROCESSING_FAILED 处理失败'),
    ('nv_provider_callback_log', 'message', 'varchar(500)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '稳定、脱敏的处理诊断，不等同于 Provider 确认正文'),
    ('nv_provider_callback_log', 'http_status', 'int', 'NO', NULL, '', NULL, NULL, '保存日志时计划回复的 ACK HTTP 状态，不保证已写出或 Provider 已收到'),
    ('nv_provider_callback_log', 'truncated', 'tinyint(1)', 'NO', '0', '', NULL, NULL, '脱敏报文是否因大小上限截断：0 否、1 是'),
    ('nv_referral_tier', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_referral_tier', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_referral_tier', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_referral_tier', 'tier', 'varchar(16)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '固定推荐奖励档位：GOLD 黄金、PLATINUM 铂金、DIAMOND 钻石；REGULAR 为隐式默认'),
    ('nv_referral_tier', 'threshold', 'int', 'NO', NULL, '', NULL, NULL, '晋级要求的有效直接推荐人数，必须为正整数且随档位严格递增'),
    ('nv_referral_tier', 'rate', 'decimal(5,2)', 'NO', NULL, '', NULL, NULL, '推荐档位奖励百分比，精确到两位小数，以充值平台入账金额为基数；应用编辑要求大于 0 且小于 100'),
    ('nv_referral_tier', 'sort_order', 'int', 'NO', NULL, '', NULL, NULL, '推荐档位的固定顺序，GOLD、PLATINUM、DIAMOND 依次为 1、2、3'),
    ('nv_payment_bank', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '支付银行 ID，独立于各 Provider 的银行路由代码'),
    ('nv_payment_bank', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记，零表示有效记录'),
    ('nv_payment_bank', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_payment_bank', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_payment_bank', 'name', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '银行展示名称，校验后保留原值'),
    ('nv_payment_bank', 'symbol', 'varchar(400)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_bin', '服务端从银行名称删除 ASCII 空格并按 Locale.ROOT 大写得到的唯一合并标识'),
    ('nv_payment_bank', 'enabled', 'tinyint(1)', 'NO', '1', '', NULL, NULL, '是否允许新绑定账户和提交提现：0 否、1 是；不改写已有快照'),
    ('nv_payment_provider_bank_code', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '银行路由映射记录 ID'),
    ('nv_payment_provider_bank_code', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_payment_provider_bank_code', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_payment_provider_bank_code', 'payment_bank_id', 'bigint', 'NO', NULL, '', NULL, NULL, '拥有该路由代码的支付银行 ID'),
    ('nv_payment_provider_bank_code', 'provider', 'varchar(32)', 'NO', NULL, '', 'ascii', 'ascii_bin', '路由所属 Provider：nekpay、watchpay、suppay、shpay'),
    ('nv_payment_provider_bank_code', 'bank_code', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_bin', '在该 Provider 范围内唯一的银行路由代码，不是银行展示名称或支付通道代码'),
    ('nv_withdrawal_account', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '提现账户记录 ID'),
    ('nv_withdrawal_account', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_withdrawal_account', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_withdrawal_account', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '唯一绑定此账户的客户主键 nv_customer.id'),
    ('nv_withdrawal_account', 'payment_bank_id', 'bigint', 'NO', NULL, '', NULL, NULL, '关联的支付银行 ID'),
    ('nv_withdrawal_account', 'account_holder', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '收款账户户名，校验通过后按原值保存'),
    ('nv_withdrawal_account', 'account_number', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_bin', '完整收款账号，校验后按原值保存；与支付银行 ID 共同构成唯一账户身份'),
    ('nv_withdrawal_amount_option', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '提现金额选项 ID'),
    ('nv_withdrawal_amount_option', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建的 UTC 时间点'),
    ('nv_withdrawal_amount_option', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_withdrawal_amount_option', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '预定义提现金额，单位 NGN，正整数；创建或更新时必须位于当前提现范围'),
    ('nv_withdrawal', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '提现业务记录 ID'),
    ('nv_withdrawal', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '提交提现申请的 UTC 时间点'),
    ('nv_withdrawal', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新的 UTC 时间点；尚未更新时可为 NULL'),
    ('nv_withdrawal', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '所属客户 ID'),
    ('nv_withdrawal', 'payment_bank_id', 'bigint', 'NO', NULL, '', NULL, NULL, '本次提现收款银行 ID；仅在允许的业务状态下由管理员审计变更'),
    ('nv_withdrawal', 'account_holder', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '本次提现收款户名快照，与客户保存账户分开维护'),
    ('nv_withdrawal', 'account_number', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '本次提现完整收款账号快照，与客户保存账户分开维护'),
    ('nv_withdrawal', 'bank_name', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '本次提现收款银行名称快照'),
    ('nv_withdrawal', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '提现申请全额，单位 NGN，正整数并以两位小数存储；提交时一次性扣减可用余额'),
    ('nv_withdrawal', 'fee', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '提交时冻结的手续费，单位 NGN、两位小数存储；申请额乘费率后 HALF_UP 到整数'),
    ('nv_withdrawal', 'net_amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '提交时冻结的代付净额，单位 NGN、两位小数存储；申请全额减手续费，必须为正整数'),
    ('nv_withdrawal', 'status', 'varchar(32)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '提现状态：PENDING 待审核、APPROVED 已通过、TRANSFER_INITIATING 发起中、TRANSFERRING 转账中、TRANSFER_RETRY_PENDING 待重试、REJECTED 已拒绝、PAID 已支付、TRANSFER_FAILED 最终终止'),
    ('nv_withdrawal', 'review_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '管理员通过或拒绝审核的 UTC 时间点；未审核时为 NULL'),
    ('nv_withdrawal', 'paid_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '代付成功结果应用的 UTC 时间点；尚未成功时为 NULL'),
    ('nv_withdrawal', 'rejection_reason', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '管理员拒绝提现的原因；未拒绝时为 NULL'),
    ('nv_withdrawal', 'remark', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '管理员内部备注；可通过传入 NULL 清空'),
    ('nv_withdrawal', 'termination_reason', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '管理员最终终止提现时记录的原因；终止后保留首次原因，其他状态为 NULL'),
    ('nv_withdrawal_recipient_change_log', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '收款人变更证据 ID'),
    ('nv_withdrawal_recipient_change_log', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '执行收款人变更的 UTC 时间点'),
    ('nv_withdrawal_recipient_change_log', 'withdrawal_id', 'bigint', 'NO', NULL, '', NULL, NULL, '被修改收款人的提现记录 ID'),
    ('nv_withdrawal_recipient_change_log', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '提现所属客户 ID'),
    ('nv_withdrawal_recipient_change_log', 'admin_id', 'bigint', 'NO', NULL, '', NULL, NULL, '执行变更的管理员对应的 RBAC 用户主键 az_user.id'),
    ('nv_withdrawal_recipient_change_log', 'reason', 'varchar(500)', 'YES', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '可选的变更原因；未提供或仅空白时为 NULL'),
    ('nv_withdrawal_recipient_change_log', 'before_payment_bank_id', 'bigint', 'NO', NULL, '', NULL, NULL, '变更前支付银行 ID'),
    ('nv_withdrawal_recipient_change_log', 'before_bank_name', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更前银行名称'),
    ('nv_withdrawal_recipient_change_log', 'before_account_holder', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更前收款户名'),
    ('nv_withdrawal_recipient_change_log', 'before_account_number', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更前完整收款账号'),
    ('nv_withdrawal_recipient_change_log', 'after_payment_bank_id', 'bigint', 'NO', NULL, '', NULL, NULL, '变更后支付银行 ID'),
    ('nv_withdrawal_recipient_change_log', 'after_bank_name', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更后银行名称'),
    ('nv_withdrawal_recipient_change_log', 'after_account_holder', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更后收款户名'),
    ('nv_withdrawal_recipient_change_log', 'after_account_number', 'varchar(191)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '变更后完整收款账号'),
    ('nv_content_lock', 'name', 'varchar(64)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '固定锁名称，用于串行化同一内容规则下的并发操作'),
    ('nv_banner', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_banner', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('nv_banner', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_banner', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_banner', 'image_object_key', 'varchar(500)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '托管图片的稳定对象键，业务记录不存储展示 URL'),
    ('nv_banner', 'sort', 'int', 'NO', '0', '', NULL, NULL, '轮播展示顺序，数值越小越靠前，同值按主键排序'),
    ('nv_banner', 'enabled', 'tinyint', 'NO', '0', '', NULL, NULL, '是否启用；仅启用内容可进入客户侧可见内容集合。0 表示否或停用，1 表示是或启用'),
    ('nv_news', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_news', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('nv_news', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_news', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_news', 'cover_image_object_key', 'varchar(500)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '新闻封面的托管图片对象键'),
    ('nv_news', 'publication_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '新闻发布时间，使用 UTC 时间点'),
    ('nv_news', 'view_count', 'bigint', 'NO', '0', '', NULL, NULL, '新闻累计浏览次数，可由管理员指定非负值'),
    ('nv_news', 'enabled', 'tinyint', 'NO', '0', '', NULL, NULL, '是否启用；仅启用内容可进入客户侧可见内容集合。0 表示否或停用，1 表示是或启用'),
    ('nv_news_variant', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_news_variant', 'news_id', 'bigint', 'NO', NULL, '', NULL, NULL, '所属新闻主键'),
    ('nv_news_variant', 'locale', 'varchar(20)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语'),
    ('nv_news_variant', 'title', 'varchar(255)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '当前语言的内容标题'),
    ('nv_news_variant', 'body', 'mediumtext', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '按校验通过的原文存储的富文本 HTML；图片以 data-object-key 保存稳定身份，不存储展示 src'),
    ('nv_announcement', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_announcement', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '逻辑删除标记：0 表示有效，1 表示已删除'),
    ('nv_announcement', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_announcement', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_announcement', 'enabled', 'tinyint', 'NO', '0', '', NULL, NULL, '是否启用；仅启用内容可进入客户侧可见内容集合。0 表示否或停用，1 表示是或启用'),
    ('nv_announcement', 'published_at', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '最近一次启用公告的 UTC 时间点；从未启用为 NULL，不等同于创建或编辑时间'),
    ('nv_announcement', 'scope', 'varchar(32)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '公告受众：ALL_CUSTOMERS 全部客户、SPECIFIC_CUSTOMERS 指定客户集合'),
    ('nv_announcement_variant', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_announcement_variant', 'announcement_id', 'bigint', 'NO', NULL, '', NULL, NULL, '所属公告主键'),
    ('nv_announcement_variant', 'locale', 'varchar(20)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语'),
    ('nv_announcement_variant', 'title', 'varchar(255)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '当前语言的内容标题'),
    ('nv_announcement_variant', 'body', 'mediumtext', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '按校验通过的原文存储的富文本 HTML；图片以 data-object-key 保存稳定身份，不存储展示 src'),
    ('nv_announcement_recipient', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_announcement_recipient', 'announcement_id', 'bigint', 'NO', NULL, '', NULL, NULL, '所属公告主键'),
    ('nv_announcement_recipient', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '客户主键，与 RBAC 用户主键不同'),
    ('nv_about_us_variant', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_about_us_variant', 'locale', 'varchar(20)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语'),
    ('nv_about_us_variant', 'body', 'mediumtext', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '按校验通过的原文存储的富文本 HTML；图片以 data-object-key 保存稳定身份，不存储展示 src'),
    ('nv_product_category', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_product_category', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '框架保留的删除标记，正常记录为 0；市场管理的删除路径直接物理删除符合条件的记录'),
    ('nv_product_category', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_product_category', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_product_category', 'name', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_0900_as_ci', '产品分类展示名称'),
    ('nv_product_category', 'code', 'varchar(64)', 'NO', NULL, '', 'ascii', 'ascii_bin', '产品分类唯一业务编码；分类被任意产品引用后不可修改'),
    ('nv_product', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_product', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '框架保留的删除标记，正常记录为 0；市场管理的删除路径直接物理删除符合条件的记录'),
    ('nv_product', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_product', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_product', 'category_id', 'bigint', 'NO', NULL, '', NULL, NULL, '产品所属分类主键，创建后不可修改'),
    ('nv_product', 'name', 'varchar(100)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_0900_as_ci', '收益产品展示名称'),
    ('nv_product', 'image', 'varchar(1024)', 'NO', NULL, '', 'utf8mb4', 'utf8mb4_unicode_ci', '托管图片的稳定对象键，业务记录不存储展示 URL'),
    ('nv_product', 'period_days', 'smallint unsigned', 'NO', NULL, '', NULL, NULL, '持续的连续自然日数，1 至 3650；非工作日仍消耗期限，成功购买后由业务限制修改'),
    ('nv_product', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '购买该产品所需的本金，单位为 NGN、最多两位小数，范围 0.01 至 9999999999.99；有成功订单后不可修改'),
    ('nv_product', 'daily_earning_rate', 'decimal(5,2)', 'NO', NULL, '', NULL, NULL, '产品默认日收益率，按订单本金计算，单位为百分比、最多两位小数，范围 0.01 至 100.00；客户覆盖值优先，有成功订单后不可修改'),
    ('nv_product', 'level', 'tinyint unsigned', 'NO', NULL, '', NULL, NULL, '分类内的产品等级，取 1 至 255，与推荐层级和推荐档位不同；创建后不可修改'),
    ('nv_product', 'status', 'varchar(16)', 'NO', NULL, '', 'ascii', 'ascii_bin', '是否允许新购买：ENABLED 启用、DISABLED 停用；不影响既有订单领取和转出收益'),
    ('nv_customer_product_order', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_customer_product_order', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '框架保留的删除标记，正常记录为 0；成功购买的订单由业务长期保留，不提供删除流程'),
    ('nv_customer_product_order', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_customer_product_order', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '记录最近更新时间，使用 UTC 时间点；尚未更新时可为空'),
    ('nv_customer_product_order', 'order_no', 'varchar(64)', 'NO', NULL, '', 'ascii', 'ascii_bin', '收益产品订单的唯一业务编号'),
    ('nv_customer_product_order', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '客户主键，与 RBAC 用户主键不同'),
    ('nv_customer_product_order', 'product_id', 'bigint', 'NO', NULL, '', NULL, NULL, '收益产品主键'),
    ('nv_customer_product_order', 'start_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '订单购买生效时间，使用 UTC 时间点'),
    ('nv_customer_product_order', 'end_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '订单到期 UTC 时间点；按购买时工作时区的购买日加连续自然日周期取当地零点，到达即不可领取收益'),
    ('nv_customer_product_order', 'completed_days', 'smallint unsigned', 'NO', '0', '', NULL, NULL, '该订单已成功领取工作收益的次数；不等于已经过的自然日数'),
    ('nv_customer_product_order', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '购买时锁定的订单本金，单位为 NGN、两位小数，不属于可转出的收益余额'),
    ('nv_customer_product_order', 'earned_amount', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '订单累计已产生收益，单位为 NGN、两位小数，不因收益转出减少'),
    ('nv_customer_product_order', 'earning_balance', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '尚未转入客户可用余额的收益，单位为 NGN、两位小数，不包含订单本金'),
    ('nv_customer_product_order', 'last_earning', 'decimal(19,2)', 'NO', '0.00', '', NULL, NULL, '最近一次领取的工作收益，单位为 NGN、两位小数；未领取时为零'),
    ('nv_customer_product_order', 'last_earning_date', 'date', 'YES', NULL, '', NULL, NULL, '最近一次领取收益的工作日期，按当次工作配置时区确定；未领取时为空'),
    ('nv_customer_product_ledger', 'id', 'bigint', 'NO', NULL, 'auto_increment', NULL, NULL, '记录主键'),
    ('nv_customer_product_ledger', 'del', 'tinyint', 'NO', '0', '', NULL, NULL, '框架保留删除标记，正常为 0；产品流水业务只追加，不表示数据库禁止修改'),
    ('nv_customer_product_ledger', 'create_time', 'datetime(6)', 'NO', NULL, '', NULL, NULL, '记录创建时间，使用 UTC 时间点'),
    ('nv_customer_product_ledger', 'update_time', 'datetime(6)', 'YES', NULL, '', NULL, NULL, '框架保留的 UTC 更新时间；产品流水业务只追加，正常为 NULL，不表示数据库禁止更新'),
    ('nv_customer_product_ledger', 'order_id', 'bigint', 'NO', NULL, '', NULL, NULL, '客户收益产品订单主键'),
    ('nv_customer_product_ledger', 'order_no', 'varchar(64)', 'NO', NULL, '', 'ascii', 'ascii_bin', '收益产品订单的唯一业务编号'),
    ('nv_customer_product_ledger', 'customer_id', 'bigint', 'NO', NULL, '', NULL, NULL, '客户主键，与 RBAC 用户主键不同'),
    ('nv_customer_product_ledger', 'product_id', 'bigint', 'NO', NULL, '', NULL, NULL, '收益产品主键'),
    ('nv_customer_product_ledger', 'level', 'tinyint unsigned', 'NO', NULL, '', NULL, NULL, '记录流水时的产品等级，与推荐层级不同'),
    ('nv_customer_product_ledger', 'type', 'tinyint unsigned', 'NO', NULL, '', NULL, NULL, '产品资金事件：1 工作收益 EARNING、2 本金转入 TRANSFER_IN、3 收益转出 TRANSFER_OUT'),
    ('nv_customer_product_ledger', 'amount', 'decimal(19,2)', 'NO', NULL, '', NULL, NULL, '该事件的正数金额，单位为 NGN、两位小数；资金方向由流水类型表达，不使用负号'),
    ('nv_customer_product_ledger', 'work_date', 'date', 'YES', NULL, '', NULL, NULL, '收益所属工作配置时区的日历日；仅 type = 1 的工作收益有值，本金转入和收益转出为 NULL');

    -- 在任何永久表 DDL 之前完成全部预检，避免缺列或旧精度被 MODIFY 静默改成当前结构。
    SELECT MIN(expected.table_name) INTO problem
    FROM fission_comment_tables_20260918 expected
    LEFT JOIN information_schema.tables actual
      ON actual.table_schema = DATABASE() AND actual.table_name = expected.table_name
    WHERE actual.table_name IS NULL OR actual.table_type <> 'BASE TABLE' OR actual.engine <> 'InnoDB'
       OR (expected.expected_collation IS NOT NULL
           AND NOT (BINARY actual.table_collation <=> BINARY expected.expected_collation));
    IF problem IS NOT NULL THEN
        SET error_message = CONCAT('COMMENT migration blocked: table ', problem);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = error_message;
    END IF;

    SELECT MIN(CONCAT(expected.table_name, '.', expected.column_name)) INTO problem
    FROM fission_comment_columns_20260918 expected
    LEFT JOIN information_schema.columns actual
      ON actual.table_schema = DATABASE() AND actual.table_name = expected.table_name
     AND actual.column_name = expected.column_name
    WHERE actual.column_name IS NULL
       OR NOT (BINARY actual.column_type <=> BINARY expected.expected_type)
       OR NOT (BINARY actual.is_nullable <=> BINARY expected.expected_nullable)
       OR NOT (BINARY actual.column_default <=> BINARY expected.expected_default)
       OR NOT (BINARY actual.extra <=> BINARY expected.expected_extra)
       OR COALESCE(actual.generation_expression, '') <> ''
       OR NOT (BINARY actual.character_set_name <=> BINARY expected.expected_charset)
       OR (expected.expected_collation IS NOT NULL
           AND NOT (BINARY actual.collation_name <=> BINARY expected.expected_collation));
    IF problem IS NOT NULL THEN
        SET error_message = CONCAT('COMMENT migration blocked: column ', LEFT(problem, 90));
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = error_message;
    END IF;

    -- 拒绝目标表中的未知列；新增业务字段应随其自己的结构迁移更新契约。
    SELECT MIN(CONCAT(actual.table_name, '.', actual.column_name)) INTO problem
    FROM information_schema.columns actual
    JOIN fission_comment_tables_20260918 owned ON owned.table_name = actual.table_name
    LEFT JOIN fission_comment_columns_20260918 expected
      ON expected.table_name = actual.table_name AND expected.column_name = actual.column_name
    WHERE actual.table_schema = DATABASE() AND expected.column_name IS NULL;
    IF problem IS NOT NULL THEN
        SET error_message = CONCAT('COMMENT migration blocked: unexpected column ', LEFT(problem, 80));
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = error_message;
    END IF;

    OPEN table_cursor;
    table_loop: LOOP
        FETCH table_cursor INTO target_table, target_comment, actual_comment;
        IF finished THEN
            LEAVE table_loop;
        END IF;
        SET alter_parts = '';
        IF NOT (BINARY target_comment <=> BINARY actual_comment) THEN
            SET alter_parts = CONCAT('COMMENT = ''', REPLACE(target_comment, '''', ''''''), '''');
        END IF;
        BEGIN
            DECLARE columns_finished BOOLEAN DEFAULT FALSE;
            DECLARE column_cursor CURSOR FOR
                SELECT actual.column_name,
                       CONCAT(actual.column_type,
                           IF(actual.character_set_name IS NULL, '',
                               CONCAT(' CHARACTER SET ', actual.character_set_name,
                                      ' COLLATE ', actual.collation_name)),
                           IF(actual.is_nullable = 'NO', ' NOT NULL', ' NULL'),
                           CASE WHEN actual.column_default IS NOT NULL THEN
                               CONCAT(' DEFAULT ''', REPLACE(actual.column_default, '''', ''''''), '''')
                               WHEN actual.is_nullable = 'YES' THEN ' DEFAULT NULL'
                               ELSE '' END,
                           IF(actual.extra = 'auto_increment', ' AUTO_INCREMENT', ''),
                           ' COMMENT ''', REPLACE(expected.comment_text, '''', ''''''), '''')
                FROM fission_comment_columns_20260918 expected
                JOIN information_schema.columns actual
                  ON actual.table_schema = DATABASE() AND actual.table_name = expected.table_name
                 AND actual.column_name = expected.column_name
                WHERE expected.table_name = target_table
                  AND NOT (BINARY actual.column_comment <=> BINARY expected.comment_text)
                ORDER BY actual.ordinal_position;
            DECLARE CONTINUE HANDLER FOR NOT FOUND SET columns_finished = TRUE;
            OPEN column_cursor;
            column_loop: LOOP
                FETCH column_cursor INTO column_name_value, column_definition;
                IF columns_finished THEN
                    LEAVE column_loop;
                END IF;
                SET alter_parts = CONCAT(alter_parts, IF(alter_parts = '', '', ', '),
                    'MODIFY COLUMN `', column_name_value, '` ', column_definition);
            END LOOP;
            CLOSE column_cursor;
        END;
        IF alter_parts <> '' THEN
            -- 逐列显式保留字符集、排序规则与默认值；合并为每表一条 DDL，不使用 FIRST/AFTER。
            -- MySQL 8.4 对产品流水等表的这类重述可能要求 COPY；由引擎选择算法，在维护窗口执行。
            SET @fission_comment_ddl_20260918 = CONCAT('ALTER TABLE `', target_table, '` ', alter_parts);
            BEGIN
                DECLARE failure_text TEXT;
                DECLARE EXIT HANDLER FOR SQLEXCEPTION
                BEGIN
                    GET DIAGNOSTICS CONDITION 1 failure_text = MESSAGE_TEXT;
                    SET error_message = LEFT(CONCAT('COMMENT migration failed: ', target_table, ': ', failure_text), 128);
                    RESIGNAL SET MESSAGE_TEXT = error_message;
                END;
                PREPARE fission_comment_ddl FROM @fission_comment_ddl_20260918;
                SET statement_prepared = TRUE;
                EXECUTE fission_comment_ddl;
                DEALLOCATE PREPARE fission_comment_ddl;
                SET statement_prepared = FALSE;
            END;
            SET changed_tables = changed_tables + 1;
        END IF;
    END LOOP;
    CLOSE table_cursor;
    SET @fission_comment_ddl_20260918 = NULL;
    DROP TEMPORARY TABLE fission_comment_columns_20260918;
    DROP TEMPORARY TABLE fission_comment_tables_20260918;
    SELECT changed_tables AS changed_table_count;
END//
DELIMITER ;
CALL migrate_chinese_schema_comments_20260918();
DROP PROCEDURE migrate_chinese_schema_comments_20260918;
