package com.gnilc.fission.admin.schema;

import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.gnilc.fission.admin.support.AdminRoleCatalogTestSupport.activeBuiltInCatalog;
import static com.gnilc.fission.support.DatabaseSchemaTestSupport.dropAllTables;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@TestPropertySource(properties = "app.test.cleanup.enabled=true")
@Testcontainers
@SuppressWarnings("resource")
class AdminCapabilityRolesSchemaIT {
    private static final List<String> DEFAULT_ADMIN_ROLE_CODES = List.of(
            "admin",
            "cash-bonus:manage",
            "compute-wallet:record:view",
            "compute-wallet:setting:manage",
            "content:about-us:manage",
            "content:announcement:manage",
            "content:banner:manage",
            "content:news:manage",
            "customer-ledger:viewer",
            "customer:account:manage",
            "customer:balance-and-earning:manage",
            "customer:referral:manage",
            "customer:withdrawal-account:manage",
            "finance:deposit-amount:manage",
            "finance:deposit:process",
            "finance:deposit:view",
            "finance:payment-bank:manage",
            "finance:payment-channel:manage",
            "finance:payment-transaction-diagnostics:view",
            "finance:withdrawal-amount:manage",
            "finance:withdrawal:execute",
            "finance:withdrawal:review",
            "i18n:manager",
            "image:manager",
            "lottery:manage",
            "market:category:manage",
            "market:product:manage",
            "rbac:manager",
            "setting:customer-operations:manage",
            "setting:log:view",
            "setting:payment-withdrawal:manage",
            "setting:referral-rules:manage",
            "statistics:viewer");
    private static final List<String> DEPLOYMENT_SCRIPTS = List.of(
            "01_rbac.sql", "02_admin.sql", "03_framework_permissions.sql",
            "04_rbac_permissions.sql", "05_admin_permissions.sql", "06_i18n.sql",
            "07_rbac_admin.sql", "08_customer.sql", "09_customer_permissions.sql",
            "10_image.sql", "11_customer_finance.sql", "12_customer_operations.sql",
            "13_customer_deposit.sql", "14_customer_referral.sql",
            "15_customer_withdrawal.sql", "16_payment_banks.sql",
            "17_customer_finance_permissions.sql", "18_content.sql", "19_market.sql",
            "20_admin_operations.sql", "20_cash_bonus.sql", "20_compute_wallet.sql", "20_lottery.sql",
            "21_admin_capability_roles.sql");

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse(
            System.getProperty("app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_admin_capability_roles_schema_test")
            .withUsername("test")
            .withPassword("test")
            .withCommand("--log-bin-trust-function-creators=1");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private Environment environment;

    @BeforeEach
    void loadCurrentSchema() {
        dropAllTables(jdbc, environment);
        runDeploymentScripts();
    }

    private void runDeploymentScripts() {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        DEPLOYMENT_SCRIPTS.stream()
                .map(name -> new ClassPathResource("sql/schema/" + name))
                .forEach(populator::addScript);
        populator.execute(dataSource);
    }

    @Test
    void computeWalletModuleUpgradePreservesEffectiveAccessAndCustomGrants() {
        Long recordRole = jdbc.queryForObject("SELECT id FROM az_role WHERE code='compute-wallet:record:view'", Long.class);
        Long settingsRole = jdbc.queryForObject("SELECT id FROM az_role WHERE code='compute-wallet:setting:manage'", Long.class);
        Long financeRole = jdbc.queryForObject("SELECT id FROM az_role WHERE code='setting:payment-withdrawal:manage'", Long.class);
        Long settingsPermission = jdbc.queryForObject("SELECT id FROM az_permission WHERE code='POST:/compute-wallet-admin/settings'", Long.class);
        jdbc.update("UPDATE az_role SET code='finance:compute-wallet:view' WHERE id=?", recordRole);
        jdbc.update("UPDATE az_permission SET code='POST:/setting/compute-wallet', target_identifier='/setting/compute-wallet' WHERE id=?", settingsPermission);
        jdbc.update("UPDATE az_permission SET code='POST:/setting/compute-wallet/update', target_identifier='/setting/compute-wallet/update' WHERE code='POST:/compute-wallet-admin/settings/update'");
        jdbc.update("INSERT INTO az_role_permission (del,create_time,role_id,permission_id) SELECT 0,UTC_TIMESTAMP(6),?,permission_id FROM az_role_permission WHERE role_id=? AND del=0", financeRole, settingsRole);
        jdbc.update("INSERT INTO az_role_menu (del,create_time,role_id,menu_id) SELECT 0,UTC_TIMESTAMP(6),?,menu_id FROM az_role_menu binding JOIN az_menu menu ON menu.id=binding.menu_id WHERE binding.role_id=? AND menu.name IN ('ComputeWalletSetting','ComputeWalletSettingUpdate') AND binding.del=0", financeRole, settingsRole);
        jdbc.update("DELETE FROM az_user_role WHERE role_id=?", settingsRole);
        jdbc.update("DELETE FROM az_role_permission WHERE role_id=?", settingsRole);
        jdbc.update("DELETE FROM az_role_menu WHERE role_id=?", settingsRole);
        jdbc.update("DELETE FROM az_role WHERE id=?", settingsRole);
        jdbc.update("UPDATE az_menu menu JOIN az_menu parent ON parent.name='Finance' SET menu.pid=parent.id, menu.path='/finance/compute-wallet', menu.component='/finance/compute-wallet/index' WHERE menu.name='ComputeWalletRecords'");
        jdbc.update("UPDATE az_menu menu JOIN az_menu parent ON parent.name='System' SET menu.pid=parent.id, menu.path='/setting/compute-wallet', menu.component='/setting/compute-wallet/index' WHERE menu.name='ComputeWalletSetting'");
        jdbc.update("UPDATE az_menu SET access_code='setting:compute-wallet:update' WHERE name='ComputeWalletSettingUpdate'");
        jdbc.update("DELETE binding FROM az_role_menu binding JOIN az_menu menu ON menu.id=binding.menu_id WHERE menu.name='ComputeWallet'");
        jdbc.update("DELETE FROM az_menu WHERE name='ComputeWallet'");
        jdbc.update("INSERT INTO az_role_menu (del,create_time,role_id,menu_id) SELECT 0,UTC_TIMESTAMP(6),?,id FROM az_menu WHERE name='Finance'", recordRole);
        jdbc.update("INSERT INTO az_user (del,create_time) VALUES (0,UTC_TIMESTAMP(6))");
        Long manager = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("INSERT INTO az_user_role (del,create_time,user_id,role_id) VALUES (0,UTC_TIMESTAMP(6),?,?)", manager, financeRole);
        jdbc.update("INSERT INTO az_role (del,create_time,code,name,built_in) VALUES (0,UTC_TIMESTAMP(6),'wallet-custom-read','Wallet custom read',0)");
        Long customRole = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("INSERT INTO az_role_permission (del,create_time,role_id,permission_id) VALUES (0,UTC_TIMESTAMP(6),?,?)", customRole, settingsPermission);
        jdbc.update("INSERT INTO az_role_menu (del,create_time,role_id,menu_id) SELECT 0,UTC_TIMESTAMP(6),?,id FROM az_menu WHERE name='ComputeWalletSetting'", customRole);
        var before = effectivePermissionIds(manager);
        var configuration = jdbc.queryForObject("SELECT value FROM nv_setting WHERE name='COMPUTE_WALLET_EARNING_TIERS'", String.class);
        var balances = jdbc.queryForList("SELECT id,balance,compute_wallet_balance,compute_earning_total FROM nv_customer ORDER BY id");
        String migration = "sql/schema/upgrade/compute-wallet/2026-10-05-independent-module.sql";
        runScript(migration);
        assertThat(effectivePermissionIds(manager)).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT id FROM az_role WHERE code='compute-wallet:record:view'", Long.class)).isEqualTo(recordRole);
        assertThat(jdbc.queryForList("SELECT permission_id FROM az_role_permission WHERE role_id=? AND del=0", Long.class, customRole)).containsExactly(settingsPermission);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_role_menu binding JOIN az_menu menu ON menu.id=binding.menu_id WHERE binding.role_id=? AND menu.name='ComputeWallet' AND binding.del=0", Integer.class, customRole)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT value FROM nv_setting WHERE name='COMPUTE_WALLET_EARNING_TIERS'", String.class)).isEqualTo(configuration);
        assertThat(jdbc.queryForList("SELECT id,balance,compute_wallet_balance,compute_earning_total FROM nv_customer ORDER BY id")).isEqualTo(balances);
        var bindings = jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id");
        runScript(migration);
        assertThat(jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id")).isEqualTo(bindings);
        assertThat(effectivePermissionIds(manager)).isEqualTo(before);
        runScript("sql/schema/21_admin_capability_roles.sql");
        assertThat(activeBuiltInCatalog(jdbc)).containsExactlyInAnyOrderElementsOf(expectedBuiltInRoleCatalog());
        assertThat(effectivePermissionIds(manager)).isEqualTo(before);
    }

    private List<Long> effectivePermissionIds(Long userId) {
        return jdbc.queryForList("SELECT DISTINCT binding.permission_id FROM az_user_role assignment JOIN az_role_permission binding ON binding.role_id=assignment.role_id WHERE assignment.user_id=? AND assignment.del=0 AND binding.del=0 ORDER BY binding.permission_id", Long.class, userId);
    }

    @Test
    void bankSynchronizationUpgradeAddsOnlyItsManagementGrantsAndCanRepeat() {
        var assignments = jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id");
        jdbc.update("DELETE binding FROM az_role_permission binding JOIN az_permission permission ON permission.id=binding.permission_id WHERE permission.code='POST:/payment-bank/synchronize'");
        jdbc.update("DELETE binding FROM az_role_menu binding JOIN az_menu menu ON menu.id=binding.menu_id WHERE menu.name='PaymentBankSynchronize'");
        jdbc.update("DELETE FROM az_permission WHERE code='POST:/payment-bank/synchronize'");
        jdbc.update("DELETE FROM az_menu WHERE name='PaymentBankSynchronize'");
        jdbc.update("DELETE FROM sys_i18n WHERE message_key='menu.finance.paymentBank.synchronize'");
        runScript("sql/schema/upgrade/payment/2026-09-22-payment-bank-synchronize-action.sql");
        assertThat(activeBuiltInCatalog(jdbc)).containsExactlyInAnyOrderElementsOf(expectedBuiltInRoleCatalog());
        assertThat(jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id")).isEqualTo(assignments);
        var permissions = jdbc.queryForList("SELECT * FROM az_permission ORDER BY id");
        var menus = jdbc.queryForList("SELECT * FROM az_menu ORDER BY id");
        var grants = jdbc.queryForList("SELECT * FROM az_role_permission ORDER BY id");
        var menuGrants = jdbc.queryForList("SELECT * FROM az_role_menu ORDER BY id");
        var messages = jdbc.queryForList("SELECT * FROM sys_i18n ORDER BY id");
        runScript("sql/schema/upgrade/payment/2026-09-22-payment-bank-synchronize-action.sql");
        assertThat(jdbc.queryForList("SELECT * FROM az_permission ORDER BY id")).isEqualTo(permissions);
        assertThat(jdbc.queryForList("SELECT * FROM az_menu ORDER BY id")).isEqualTo(menus);
        assertThat(jdbc.queryForList("SELECT * FROM az_role_permission ORDER BY id")).isEqualTo(grants);
        assertThat(jdbc.queryForList("SELECT * FROM az_role_menu ORDER BY id")).isEqualTo(menuGrants);
        assertThat(jdbc.queryForList("SELECT * FROM sys_i18n ORDER BY id")).isEqualTo(messages);
        assertThat(jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id")).isEqualTo(assignments);
    }

    @Test
    void descendantPageUpgradeRetiresTeamInfoAndPreservesCustomRoleOwnership() {
        jdbc.update("""
                INSERT INTO az_role (del,create_time,code,name,built_in)
                VALUES (0,UTC_TIMESTAMP(6),'custom:customer-list','Customer auditor',0),
                       (0,UTC_TIMESTAMP(6),'custom:unrelated','Unrelated auditor',0)
                """);
        jdbc.update("""
                INSERT INTO az_role_menu (del,create_time,role_id,menu_id)
                SELECT 0,UTC_TIMESTAMP(6),role.id,menu.id FROM az_role role
                JOIN az_menu menu ON menu.name IN ('Customer','CustomerList')
                WHERE role.code='custom:customer-list'
                """);
        jdbc.update("""
                DELETE binding FROM az_role_menu binding
                JOIN az_menu menu ON menu.id=binding.menu_id
                WHERE menu.name='CustomerTeamMembers'
                """);
        jdbc.update("DELETE FROM az_menu WHERE name='CustomerTeamMembers'");
        jdbc.update("DELETE FROM sys_i18n WHERE message_key='menu.customer.teamMembers.title'");
        jdbc.update("""
                INSERT INTO az_permission
                    (del,create_time,code,name,target_identifier,target_qualifier,built_in)
                VALUES (0,UTC_TIMESTAMP(6),'GET:/customer/team-info/{id}',
                        'GET:/customer/team-info/{id}','/customer/team-info/{id}','GET',1)
                """);
        Long retiredPermissionId = jdbc.queryForObject(
                "SELECT id FROM az_permission WHERE code='GET:/customer/team-info/{id}'", Long.class);
        jdbc.update("""
                INSERT INTO az_role_permission (del,create_time,role_id,permission_id)
                SELECT 0,UTC_TIMESTAMP(6),id,? FROM az_role
                WHERE code IN ('customer:account:manage','customer:balance-and-earning:manage',
                               'customer:referral:manage','customer:withdrawal-account:manage',
                               'custom:customer-list','custom:unrelated')
                """, retiredPermissionId);
        jdbc.update("""
                INSERT INTO az_role_permission (del,create_time,role_id,permission_id)
                SELECT 0,UTC_TIMESTAMP(6),role.id,permission.id FROM az_role role
                JOIN az_permission permission ON permission.code='GET:/customer/info/{id}'
                WHERE role.code IN ('custom:customer-list','custom:unrelated')
                """);
        jdbc.update("INSERT INTO az_user (del,create_time) VALUES (0,UTC_TIMESTAMP(6))");
        Long customUserId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO az_user_role (del,create_time,user_id,role_id)
                SELECT 0,UTC_TIMESTAMP(6),?,id FROM az_role
                WHERE code IN ('custom:customer-list','custom:unrelated')
                """, customUserId);
        String unrelatedPermissionsQuery = "SELECT * FROM az_permission WHERE id<>? ORDER BY id";
        String unrelatedBindingsQuery = "SELECT * FROM az_role_permission WHERE permission_id<>? ORDER BY id";
        var permissions = jdbc.queryForList(unrelatedPermissionsQuery, retiredPermissionId);
        var permissionBindings = jdbc.queryForList(unrelatedBindingsQuery, retiredPermissionId);
        var unrelatedMenus = jdbc.queryForList("SELECT * FROM az_menu ORDER BY id");
        var unrelatedMenuBindings = jdbc.queryForList("SELECT * FROM az_role_menu ORDER BY id");
        var assignments = jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id");
        String migration = "sql/schema/upgrade/customer/2026-10-18-customer-descendants.sql";
        runScript(migration);
        assertThat(activeBuiltInCatalog(jdbc)).containsExactlyInAnyOrderElementsOf(expectedBuiltInRoleCatalog());
        assertThat(jdbc.queryForObject("SELECT del FROM az_permission WHERE id=?",
                Integer.class, retiredPermissionId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role_permission WHERE permission_id=? AND del=1
                """, Integer.class, retiredPermissionId)).isEqualTo(6);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role_permission WHERE permission_id=? AND del=0
                """, Integer.class, retiredPermissionId)).isZero();
        assertThat(jdbc.queryForList(unrelatedPermissionsQuery, retiredPermissionId)).isEqualTo(permissions);
        assertThat(jdbc.queryForList(unrelatedBindingsQuery, retiredPermissionId)).isEqualTo(permissionBindings);
        assertThat(jdbc.queryForList("SELECT * FROM az_menu WHERE name<>'CustomerTeamMembers' ORDER BY id"))
                .isEqualTo(unrelatedMenus);
        assertThat(jdbc.queryForList("""
                SELECT binding.* FROM az_role_menu binding
                JOIN az_menu menu ON menu.id=binding.menu_id
                WHERE menu.name<>'CustomerTeamMembers' ORDER BY binding.id
                """)).isEqualTo(unrelatedMenuBindings);
        assertThat(jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id")).isEqualTo(assignments);
        assertThat(roleMenuNames("custom:customer-list"))
                .containsExactlyInAnyOrder("Customer", "CustomerList", "CustomerTeamMembers");
        assertThat(roleMenuNames("custom:unrelated")).isEmpty();
        assertThat(jdbc.queryForMap("""
                SELECT menu.path,menu.component,menu.hide_in_menu,menu.keep_alive,
                       menu.active_path,parent.name AS parent_name
                FROM az_menu menu JOIN az_menu parent ON parent.id=menu.pid
                WHERE menu.name='CustomerTeamMembers'
                """))
                .containsEntry("path", "/customer/:customerId/team")
                .containsEntry("component", "/customer/team-members/index")
                .containsEntry("hide_in_menu", true)
                .containsEntry("keep_alive", false)
                .containsEntry("active_path", "/customer/list")
                .containsEntry("parent_name", "Customer");
        var allPermissions = jdbc.queryForList("SELECT * FROM az_permission ORDER BY id");
        var allPermissionBindings = jdbc.queryForList("SELECT * FROM az_role_permission ORDER BY id");
        var menus = jdbc.queryForList("SELECT * FROM az_menu ORDER BY id");
        var bindings = jdbc.queryForList("SELECT * FROM az_role_menu ORDER BY id");
        var messages = jdbc.queryForList("SELECT * FROM sys_i18n ORDER BY id");
        runScript(migration);
        assertThat(jdbc.queryForList("SELECT * FROM az_menu ORDER BY id")).isEqualTo(menus);
        assertThat(jdbc.queryForList("SELECT * FROM az_role_menu ORDER BY id")).isEqualTo(bindings);
        assertThat(jdbc.queryForList("SELECT * FROM sys_i18n ORDER BY id")).isEqualTo(messages);
        assertThat(jdbc.queryForList("SELECT * FROM az_permission ORDER BY id")).isEqualTo(allPermissions);
        assertThat(jdbc.queryForList("SELECT * FROM az_role_permission ORDER BY id")).isEqualTo(allPermissionBindings);
        assertThat(jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id")).isEqualTo(assignments);
        jdbc.update("""
                DELETE binding FROM az_role_menu binding
                JOIN az_menu menu ON menu.id=binding.menu_id
                JOIN az_role role ON role.id=binding.role_id
                WHERE menu.name='CustomerTeamMembers' AND role.code='custom:customer-list'
                """);
        jdbc.update("UPDATE az_permission SET del=0 WHERE id=?", retiredPermissionId);
        jdbc.update("UPDATE az_role_permission SET del=0 WHERE permission_id=?", retiredPermissionId);
        runDeploymentScripts();
        assertThat(jdbc.queryForObject("SELECT del FROM az_permission WHERE id=?",
                Integer.class, retiredPermissionId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role_permission WHERE permission_id=? AND del=1
                """, Integer.class, retiredPermissionId)).isEqualTo(6);
        assertThat(jdbc.queryForList(unrelatedBindingsQuery, retiredPermissionId)).isEqualTo(permissionBindings);
        assertThat(jdbc.queryForList("SELECT * FROM az_user_role ORDER BY id")).isEqualTo(assignments);
        var retiredPermission = jdbc.queryForMap("SELECT * FROM az_permission WHERE id=?", retiredPermissionId);
        var retiredBindings = jdbc.queryForList(
                "SELECT * FROM az_role_permission WHERE permission_id=? ORDER BY id", retiredPermissionId);
        runScript("sql/schema/12_customer_operations.sql");
        assertThat(jdbc.queryForMap("SELECT * FROM az_permission WHERE id=?", retiredPermissionId))
                .isEqualTo(retiredPermission);
        assertThat(jdbc.queryForList(
                "SELECT * FROM az_role_permission WHERE permission_id=? ORDER BY id", retiredPermissionId))
                .isEqualTo(retiredBindings);
        assertThat(roleMenuNames("custom:customer-list"))
                .containsExactlyInAnyOrder("Customer", "CustomerList");
    }

    @Test
    void currentSchemaDefinesModuleRolesWithoutJobOrActionRoles() {
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM az_role WHERE del = 0", Integer.class))
                .isEqualTo(34);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_permission binding
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.del = 0
                   AND role.built_in = 1
                 WHERE binding.del = 0
                """, Integer.class)).isEqualTo(239);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_menu binding
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.del = 0
                   AND role.built_in = 1
                 WHERE binding.del = 0
                """, Integer.class)).isEqualTo(182);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE del = 0
                   AND built_in = 1
                   AND name LIKE '%员%'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForList("""
                SELECT code
                  FROM az_role
                 WHERE del = 0
                   AND (code IN (
                       'system:administrator',
                       'business:administrator',
                       'operations:administrator',
                       'business:operator',
                       'setting:manager',
                       'business-setting:manager',
                       'support:manager',
                       'customer:manager',
                       'finance:manager',
                       'deposit:manager',
                       'deposit:operator',
                       'withdrawal:manager',
                       'content:manager',
                       'market:manager',
                       'payment-channel:viewer')
                        OR code LIKE 'migration:access-snapshot:%')
                 ORDER BY code
                """, String.class)).isEmpty();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE del = 0
                   AND code NOT IN (
                       'admin', 'customer', 'rbac:manager', 'i18n:manager',
                       'image:manager', 'statistics:viewer',
                       'customer-ledger:viewer')
                   AND remark <> CONCAT(name, '能力')
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForList("""
                SELECT CONCAT(code, ':', name, ':', remark)
                  FROM az_role
                 WHERE del = 0
                   AND code IN (
                       'admin', 'customer', 'rbac:manager', 'i18n:manager',
                       'image:manager', 'statistics:viewer',
                       'customer-ledger:viewer')
                 ORDER BY code
                """, String.class)).containsExactly(
                        "admin:Admin 基础访问:Admin User 基础访问",
                        "customer:客户基础访问:Customer 基础访问",
                        "customer-ledger:viewer:客户账本查看:查看客户余额账本",
                        "i18n:manager:国际化配置管理:维护动态国际化配置",
                        "image:manager:托管图片管理:查看和删除托管图片",
                        "rbac:manager:RBAC 管理:维护后台用户、角色、权限和菜单",
                        "statistics:viewer:运营统计查看:查看运营统计数据");
    }

    @Test
    void capabilityRoleCatalogMatchesTheExactApprovedMatrix() {
        assertThat(activeBuiltInCatalog(jdbc))
                .containsExactlyInAnyOrderElementsOf(expectedBuiltInRoleCatalog());
    }

    @Test
    void cashBonusPublishesOnlyTheOfferAndGrantsMenuAncestorsAndActions() {
        assertThat(jdbc.queryForList("""
                SELECT code FROM az_permission
                 WHERE del = 0 AND public_access = 1
                   AND (target_identifier LIKE '/cash-bonus/%' OR target_identifier LIKE '/cash-bonus-admin/%')
                """, String.class)).containsExactly("POST:/cash-bonus/offer");
        assertThat(jdbc.queryForList("""
                SELECT CONCAT(COALESCE(parent.name, ''), '|', menu.name, '|', menu.type, '|',
                              COALESCE(menu.path, menu.access_code), '|', COALESCE(menu.component, ''))
                  FROM az_role role
                  JOIN az_role_menu binding ON binding.role_id = role.id AND binding.del = 0
                  JOIN az_menu menu ON menu.id = binding.menu_id AND menu.del = 0 AND menu.status = 1
                  LEFT JOIN az_menu parent ON parent.id = menu.pid AND parent.del = 0 AND parent.status = 1
                 WHERE role.code = 'cash-bonus:manage' AND role.del = 0
                """, String.class)).containsExactlyInAnyOrder(
                        "|CashBonus|catalog|/cash-bonus|BasicLayout",
                        "CashBonus|CashBonusSettings|menu|/cash-bonus/settings|/cash-bonus/settings/index",
                        "CashBonus|CashBonusParticipants|menu|/cash-bonus/participants|/cash-bonus/participants/index",
                        "CashBonus|CashBonusRewards|menu|/cash-bonus/rewards|/cash-bonus/rewards/index",
                        "CashBonusSettings|CashBonusSettingsUpdate|button|cash-bonus:settings:update|",
                        "CashBonusSettings|CashBonusSettingsEstimate|button|cash-bonus:settings:estimate|",
                        "CashBonusParticipants|CashBonusParticipantsDetail|button|cash-bonus:participants:detail|",
                        "CashBonusParticipants|CashBonusParticipantsExport|button|cash-bonus:participants:export|",
                        "CashBonusRewards|CashBonusRewardsExport|button|cash-bonus:rewards:export|");
    }

    @Test
    void withdrawalAccountRoleOwnsOnlyItsCurrentCompleteWorkflow() {
        assertThat(rolePermissionCodes("customer:withdrawal-account:manage"))
                .containsExactlyInAnyOrder(
                        "GET:/customer/info/{id}",
                        "POST:/customer/page",
                        "POST:/customer/team/page",
                        "POST:/customer/withdrawal-account/{customerId}",
                        "POST:/customer/withdrawal-account/save",
                        "POST:/payment-bank/list");
        assertThat(roleMenuNames("customer:withdrawal-account:manage"))
                .containsExactlyInAnyOrder(
                        "Customer", "CustomerList", "CustomerTeamMembers", "CustomerWithdrawalAccount");
        assertThat(rolePermissionCodes("customer:withdrawal-account:manage"))
                .doesNotContain(
                        "POST:/payment-bank/page",
                        "POST:/payment-bank/create",
                        "POST:/payment-bank/update/{id}",
                        "POST:/payment-bank/import",
                        "POST:/customer/status/update");
    }

    @Test
    void moduleCatalogKeepsTheConfirmedCompleteAndSeparatedResponsibilities() {
        assertThat(activeRoleCount("setting:%")).isEqualTo(4);
        assertThat(activeRoleCount("customer:%")).isEqualTo(4);
        assertThat(activeRoleCount("finance:%")).isEqualTo(9);
        assertThat(activeRoleCount("compute-wallet:%")).isEqualTo(2);
        assertThat(activeRoleCount("content:%")).isEqualTo(4);
        assertThat(activeRoleCount("market:%")).isEqualTo(2);

        assertThat(rolePermissionCodes("content:banner:manage"))
                .containsExactlyInAnyOrder(
                        "POST:/banner/page",
                        "POST:/banner/create",
                        "POST:/banner/update/{id}",
                        "POST:/banner/enable/{id}",
                        "POST:/banner/disable/{id}",
                        "POST:/banner/remove/{id}");
        assertThat(roleMenuNames("content:banner:manage"))
                .containsExactlyInAnyOrder(
                        "Content", "Banner", "BannerCreate", "BannerUpdate",
                        "BannerEnable", "BannerDisable", "BannerRemove");

        assertThat(rolePermissionCodes("finance:payment-bank:manage"))
                .containsExactlyInAnyOrder(
                        "POST:/payment-bank/list",
                        "POST:/payment-bank/page",
                        "POST:/payment-bank/create",
                        "POST:/payment-bank/update/{id}",
                        "POST:/payment-bank/import",
                        "POST:/payment-bank/synchronize");
        assertThat(rolePermissionCodes("market:product:manage"))
                .containsExactlyInAnyOrder(
                        "POST:/market/category/list",
                        "POST:/market/product/page",
                        "POST:/market/product/create",
                        "POST:/market/product/update",
                        "POST:/market/product/remove/{id}")
                .doesNotContain(
                        "POST:/market/category/create",
                        "POST:/market/category/update",
                        "POST:/market/category/remove/{id}");

        assertThat(rolePermissionCodes("finance:deposit:view"))
                .containsExactlyInAnyOrder(
                        "POST:/deposit-admin/page",
                        "POST:/deposit-admin/info/{transactionNo}",
                        "POST:/payment-channel/list");
        assertThat(rolePermissionCodes("finance:deposit:process"))
                .contains(
                        "POST:/deposit-admin/complete/{transactionNo}",
                        "POST:/deposit-admin/query-order/{transactionNo}",
                        "POST:/payment-transaction/data/{id}",
                        "POST:/provider-callback-log/page",
                        "POST:/provider-callback-log/payload/{id}")
                .doesNotContain("POST:/payment-transaction/page");
        assertThat(rolePermissionCodes("finance:withdrawal:review"))
                .contains(
                        "POST:/withdrawal-admin/approve/{id}",
                        "POST:/withdrawal-admin/reject/{id}",
                        "POST:/withdrawal-admin/remark/{id}")
                .doesNotContain(
                        "POST:/withdrawal-admin/initiate-transfer/{id}",
                        "POST:/payment-transaction/data/{id}");
        assertThat(rolePermissionCodes("finance:withdrawal:execute"))
                .contains(
                        "POST:/withdrawal-admin/initiate-transfer/{id}",
                        "POST:/withdrawal-admin/recipient/{id}",
                        "POST:/withdrawal-admin/terminate-transfer/{id}",
                        "POST:/payment-bank/list",
                        "POST:/payment-transaction/data/{id}")
                .doesNotContain(
                        "POST:/withdrawal-admin/approve/{id}",
                        "POST:/withdrawal-admin/reject/{id}",
                        "POST:/withdrawal-admin/remark/{id}",
                        "POST:/payment-transaction/page");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM (
                       SELECT code
                         FROM az_role
                        WHERE del = 0
                        GROUP BY code
                       HAVING COUNT(*) > 1
                  ) duplicates
                """, Integer.class)).isZero();
        assertThat(activeDuplicateCount("az_role_permission", "role_id, permission_id"))
                .isZero();
        assertThat(activeDuplicateCount("az_role_menu", "role_id, menu_id"))
                .isZero();
    }

    @Test
    void repeatedCurrentSchemaPreservesOperatorAssignmentsAndOnlyRestoresBaseline() {
        assertThat(adminRoleCodes("admin")).containsExactlyElementsOf(DEFAULT_ADMIN_ROLE_CODES);
        assertThat(adminRoleCodes("qi176531")).containsExactly("admin");
        assertThat(adminRoleCodes("qi1767643")).containsExactly("admin");
        assertThat(adminRoleCodes("qi298743")).containsExactly("admin");

        jdbc.update("""
                INSERT INTO az_role (
                    del, create_time, update_time, code, name, remark, built_in
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL,
                    'custom:customer-audit', '客户审计', '运营维护的自定义角色', 0
                )
                """);
        jdbc.update("""
                INSERT INTO az_role_permission (
                    del, create_time, update_time, role_id, permission_id
                )
                SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
                  FROM az_role role
                  JOIN az_permission permission
                    ON permission.code = 'POST:/customer/page'
                 WHERE role.code = 'custom:customer-audit'
                """);
        jdbc.update("""
                INSERT INTO az_role_menu (
                    del, create_time, update_time, role_id, menu_id
                )
                SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
                  FROM az_role role
                  JOIN az_menu menu ON menu.name = 'CustomerList'
                 WHERE role.code = 'custom:customer-audit'
                """);
        jdbc.update("""
                INSERT INTO az_user_role (
                    del, create_time, update_time, user_id, role_id
                )
                SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
                  FROM sys_admin admin
                  JOIN az_role role
                    ON role.code IN (
                        'custom:customer-audit',
                        'customer:withdrawal-account:manage'
                    )
                 WHERE admin.username = 'qi298743'
                """);
        jdbc.update("""
                INSERT INTO az_user_role (
                    del, create_time, update_time, user_id, role_id
                )
                SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
                  FROM sys_admin admin
                  JOIN az_role role ON role.code = 'customer:account:manage'
                 WHERE admin.username = 'qi176531'
                """);

        runDeploymentScripts();

        assertThat(adminRoleCodes("admin")).containsExactlyElementsOf(DEFAULT_ADMIN_ROLE_CODES);
        assertThat(adminRoleCodes("qi176531"))
                .containsExactly("admin", "customer:account:manage");
        assertThat(adminRoleCodes("qi1767643")).containsExactly("admin");
        assertThat(adminRoleCodes("qi298743")).containsExactly(
                "admin", "custom:customer-audit", "customer:withdrawal-account:manage");
        assertThat(rolePermissionCodes("custom:customer-audit"))
                .containsExactly("POST:/customer/page");
        assertThat(roleMenuNames("custom:customer-audit"))
                .containsExactly("CustomerList");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE code = 'custom:customer-audit'
                   AND name = '客户审计'
                   AND remark = '运营维护的自定义角色'
                   AND built_in = 0
                   AND del = 0
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void emptySchemaAssignsEveryAdminManagementRoleOnlyToDefaultAdmin() {
        assertThat(adminRoleCodes("admin")).containsExactlyElementsOf(DEFAULT_ADMIN_ROLE_CODES);
        assertThat(adminRoleCodes("qi176531")).containsExactly("admin");
        assertThat(adminRoleCodes("qi1767643")).containsExactly("admin");
        assertThat(adminRoleCodes("qi298743")).containsExactly("admin");

        jdbc.update("""
                DELETE binding
                  FROM az_user_role binding
                  JOIN sys_admin admin ON admin.user_id = binding.user_id
                 JOIN az_role role ON role.id = binding.role_id
                 WHERE admin.username = 'admin'
                   AND role.code IN ('customer:account:manage', 'cash-bonus:manage')
                """);
        runDeploymentScripts();

        assertThat(adminRoleCodes("admin")).containsExactlyElementsOf(
                DEFAULT_ADMIN_ROLE_CODES.stream()
                        .filter(code -> !code.equals("customer:account:manage") && !code.equals("cash-bonus:manage"))
                        .toList());
    }

    @Test
    void currentSchemaRejectsActiveLegacyRolesWithoutChangingTheirAssignments() {
        jdbc.update("""
                INSERT INTO az_role (
                    del, create_time, update_time, code, name, remark, built_in
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL,
                    'customer:manager', '旧客户管理', '旧角色待清理', 1
                )
                """);
        jdbc.update("""
                INSERT INTO az_user_role (
                    del, create_time, update_time, user_id, role_id
                )
                SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
                  FROM sys_admin admin
                  JOIN az_role role ON role.code = 'customer:manager'
                 WHERE admin.username = 'qi298743'
                """);

        assertThatThrownBy(() -> runScript("sql/schema/21_admin_capability_roles.sql"))
                .isInstanceOf(org.springframework.jdbc.datasource.init.ScriptStatementFailedException.class);

        assertThat(adminRoleCodes("qi298743"))
                .containsExactly("admin", "customer:manager");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE code = 'customer:manager'
                   AND del = 0
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void currentSchemaRejectsUnexpectedBuiltInRolesWithoutChangingAssignments() {
        jdbc.update("""
                INSERT INTO az_role (
                    del, create_time, update_time, code, name, remark, built_in
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL,
                    'content:banner:update', '旧 Banner 修改',
                    '上一版 action-style Role', 1
                )
                """);
        jdbc.update("""
                INSERT INTO az_user_role (
                    del, create_time, update_time, user_id, role_id
                )
                SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
                  FROM sys_admin admin
                  JOIN az_role role ON role.code = 'content:banner:update'
                 WHERE admin.username = 'qi298743'
                """);

        assertThatThrownBy(() -> runScript("sql/schema/21_admin_capability_roles.sql"))
                .isInstanceOf(org.springframework.jdbc.datasource.init.ScriptStatementFailedException.class);

        assertThat(adminRoleCodes("qi298743"))
                .containsExactly("admin", "content:banner:update");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE code = 'content:banner:update'
                   AND built_in = 1
                   AND del = 0
                """, Integer.class)).isEqualTo(1);
    }

    private void runScript(String path) {
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
    }

    private List<String> rolePermissionCodes(String roleCode) {
        return jdbc.queryForList("""
                SELECT permission.code
                  FROM az_role_permission binding
                  JOIN az_role role
                    ON role.id = binding.role_id AND role.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id
                   AND permission.del = 0
                 WHERE role.code = ?
                   AND binding.del = 0
                 ORDER BY permission.code
                """, String.class, roleCode);
    }

    private List<String> expectedBuiltInRoleCatalog() {
        ClassPathResource catalog = new ClassPathResource(
                "sql/fixture/admin_capability_role_expected_catalog.txt");
        try {
            return catalog.getContentAsString(StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read expected Role catalog", exception);
        }
    }

    private int activeRoleCount(String codePattern) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE del = 0
                   AND code LIKE ?
                """, Integer.class, codePattern);
    }

    private int activeDuplicateCount(String table, String columns) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM (
                       SELECT %s
                         FROM %s
                        WHERE del = 0
                        GROUP BY %s
                       HAVING COUNT(*) > 1
                  ) duplicates
                """.formatted(columns, table, columns), Integer.class);
    }

    private List<String> roleMenuNames(String roleCode) {
        return jdbc.queryForList("""
                SELECT menu.name
                  FROM az_role_menu binding
                  JOIN az_role role
                    ON role.id = binding.role_id AND role.del = 0
                  JOIN az_menu menu
                    ON menu.id = binding.menu_id AND menu.del = 0
                 WHERE role.code = ?
                   AND binding.del = 0
                 ORDER BY menu.name
                """, String.class, roleCode);
    }

    private List<String> adminRoleCodes(String username) {
        return jdbc.queryForList("""
                SELECT role.code
                  FROM sys_admin admin
                  JOIN az_user_role binding
                    ON binding.user_id = admin.user_id
                   AND binding.del = 0
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.del = 0
                 WHERE admin.username = ?
                   AND admin.del = 0
                 ORDER BY role.code
                """, String.class, username);
    }
}
