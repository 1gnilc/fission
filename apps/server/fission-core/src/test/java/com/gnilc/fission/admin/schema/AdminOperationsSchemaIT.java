package com.gnilc.fission.admin.schema;

import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@Testcontainers
@SuppressWarnings("resource")
class AdminOperationsSchemaIT {
    private static final List<String> KEEP_ALIVE_MENU_NAMES = List.of(
            "Admin", "Announcement", "Banner", "CustomerList", "Deposit",
            "DepositAmount", "I18nMessage", "Image", "Ledger", "Menu", "News",
            "PaymentBank", "PaymentChannel", "PaymentTransaction", "Permission",
            "Product", "ProductCategory", "Role", "SettingLog", "Withdrawal",
            "WithdrawalAmount");
    private static final List<String> DEPLOYMENT_SCRIPTS = List.of(
            "01_rbac.sql",
            "02_admin.sql",
            "03_framework_permissions.sql",
            "04_rbac_permissions.sql",
            "05_admin_permissions.sql",
            "06_i18n.sql",
            "07_rbac_admin.sql",
            "08_customer.sql",
            "09_customer_permissions.sql",
            "10_image.sql",
            "11_customer_finance.sql",
            "12_customer_operations.sql",
            "13_customer_deposit.sql",
            "14_customer_referral.sql",
            "15_customer_withdrawal.sql",
            "16_payment_banks.sql",
            "17_customer_finance_permissions.sql",
            "18_content.sql",
            "19_market.sql",
            "20_admin_operations.sql"
    );

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse(
            System.getProperty("app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_admin_operations_schema_test")
            .withUsername("test")
            .withPassword("test")
            .withCommand("--log-bin-trust-function-creators=1");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @Test
    void deploymentScriptsCanRunTwiceAndKeepOperationalScopesExact() {
        runDeploymentScripts();
        Map<String, Integer> firstRunTableRowCounts = tableRowCounts();
        Map<String, Integer> firstRunRoleMenuRowCounts = roleMenuRowCounts();
        jdbc.update("""
                UPDATE az_menu
                   SET keep_alive = 0
                 WHERE name IN (
                       'Admin', 'Announcement', 'Banner', 'CustomerList',
                       'Deposit', 'DepositAmount', 'I18nMessage', 'Image',
                       'Ledger', 'Menu', 'News', 'PaymentBank', 'PaymentChannel',
                       'PaymentTransaction', 'Permission', 'Product',
                       'ProductCategory', 'ReferralTier', 'Role', 'SettingLog',
                       'Withdrawal', 'WithdrawalAmount')
                """);
        jdbc.update("UPDATE az_menu SET keep_alive = 1 WHERE name = 'AboutUs'");
        runDeploymentScripts();

        assertThat(roleMenuRowCounts()).isEqualTo(firstRunRoleMenuRowCounts);
        assertThat(tableRowCounts()).isEqualTo(firstRunTableRowCounts);
        assertThat(keepAliveMenuNames())
                .containsExactlyInAnyOrderElementsOf(KEEP_ALIVE_MENU_NAMES);

        assertThat(columnNames("nv_announcement")).containsExactly(
                "id", "del", "create_time", "update_time", "enabled",
                "published_at", "scope");
        assertThat(indexNames("nv_announcement")).containsExactlyInAnyOrder(
                "PRIMARY", "idx_announcement_scope_enabled");
        assertThat(columnNames("nv_announcement_recipient")).containsExactly(
                "id", "announcement_id", "customer_id");
        assertThat(indexNames("nv_announcement_recipient")).containsExactlyInAnyOrder(
                "PRIMARY", "uk_announcement_recipient",
                "idx_announcement_recipient_customer");
        assertThat(columnNames("nv_about_us_variant")).containsExactly(
                "id", "locale", "body");
        assertThat(indexNames("nv_about_us_variant")).containsExactlyInAnyOrder(
                "PRIMARY", "uk_about_us_variant_locale");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN (
                       'POST:/about-us/info',
                       'POST:/about-us/update',
                       'POST:/announcement/info/{id}',
                       'POST:/announcement/recipient/search')
                   AND public_access = 0
                   AND built_in = 1
                """, Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN (
                       'POST:/about-us/current',
                       'POST:/announcement/applicable/list')
                   AND public_access = 1
                   AND built_in = 1
                """, Integer.class)).isEqualTo(2);
        assertThat(rolePermissionCodes("content:manager")).contains(
                "POST:/about-us/info",
                "POST:/about-us/update",
                "POST:/announcement/info/{id}",
                "POST:/announcement/recipient/search");
        assertThat(roleMenuNames("content:manager")).contains(
                "Content", "AboutUs", "AboutUsUpdate");
        assertThat(jdbc.queryForList(
                "SELECT name FROM nv_content_lock ORDER BY name", String.class))
                .containsExactly("BANNER_ENABLE");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE code IN (
                       'deposit:manager',
                       'deposit:operator',
                       'payment-channel:viewer',
                       'withdrawal:manager',
                       'business-setting:manager',
                       'customer-ledger:viewer',
                       'statistics:viewer')
                   AND del = 0
                   AND built_in = 1
                """, Integer.class)).isEqualTo(7);

        assertThat(rolePermissionCodes("statistics:viewer")).containsExactlyInAnyOrder(
                "POST:/statistics/overview",
                "POST:/statistics/range");
        assertThat(roleMenuNames("statistics:viewer")).isEmpty();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE name = 'Statistics' AND del = 0
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM sys_i18n
                 WHERE message_key = 'menu.statistics.title'
                """, Integer.class)).isZero();

        assertThat(rolePermissionCodes("deposit:manager")).containsExactlyInAnyOrder(
                "POST:/payment-channel/list",
                "POST:/deposit-admin/page",
                "POST:/deposit-admin/info/{transactionNo}",
                "POST:/deposit-admin/complete/{transactionNo}",
                "POST:/deposit-admin/query-order/{transactionNo}",
                "POST:/provider-callback-log/page",
                "POST:/provider-callback-log/payload/{id}",
                "POST:/payment-transaction/data/{id}");
        assertThat(rolePermissionCodes("deposit:operator")).containsExactlyInAnyOrder(
                "POST:/deposit-admin/page",
                "POST:/deposit-admin/info/{transactionNo}",
                "POST:/deposit-admin/complete/{transactionNo}",
                "POST:/deposit-admin/query-order/{transactionNo}",
                "POST:/provider-callback-log/page",
                "POST:/provider-callback-log/payload/{id}",
                "POST:/payment-transaction/data/{id}");
        assertThat(rolePermissionCodes("payment-channel:viewer")).containsExactly(
                "POST:/payment-channel/list");
        assertThat(rolePermissionCodes("withdrawal:manager")).containsExactlyInAnyOrder(
                "POST:/withdrawal-admin/page",
                "POST:/withdrawal-admin/pending-count",
                "POST:/withdrawal-admin/info/{id}",
                "POST:/withdrawal-admin/approve/{id}",
                "POST:/withdrawal-admin/reject/{id}",
                "POST:/withdrawal-admin/initiate-transfer/{id}",
                "POST:/withdrawal-admin/transfer-channels/{id}",
                "POST:/withdrawal-admin/retry-transfer/{id}",
                "POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}",
                "POST:/withdrawal-admin/confirm-transfer-succeeded/{id}",
                "POST:/withdrawal-admin/confirm-transfer-failed/{id}",
                "POST:/withdrawal-admin/terminate-transfer/{id}",
                "POST:/withdrawal-admin/recipient/{id}",
                "POST:/withdrawal-admin/query-transfer-order/{transactionNo}",
                "POST:/provider-callback-log/page",
                "POST:/provider-callback-log/payload/{id}",
                "POST:/payment-transaction/data/{id}",
                "POST:/withdrawal-admin/remark/{id}");
        assertThat(rolePermissionCodes("finance:manager")).contains(
                "POST:/withdrawal-admin/pending-count");
        assertThat(rolePermissionCodes("business-setting:manager")).containsExactlyInAnyOrder(
                "POST:/setting/reg",
                "POST:/setting/reg/update",
                "POST:/setting/log/page",
                "POST:/setting/payment",
                "POST:/setting/payment/update",
                "POST:/setting/withdrawal",
                "POST:/setting/withdrawal/update",
                "POST:/setting/work",
                "POST:/setting/work/update",
                "POST:/setting/referral-level",
                "POST:/setting/referral-level/update",
                "POST:/setting/customer-support/query",
                "POST:/setting/customer-support/update");

        assertThat(roleMenuNames("deposit:manager")).containsExactlyInAnyOrder(
                "Customer", "Deposit", "DepositComplete",
                "ProviderCallbackLog", "ProviderCallbackPayload",
                "PaymentTransactionData");
        assertThat(roleMenuNames("deposit:operator")).containsExactlyInAnyOrder(
                "Customer", "Deposit", "DepositComplete",
                "ProviderCallbackLog", "ProviderCallbackPayload",
                "PaymentTransactionData");
        assertThat(roleMenuNames("payment-channel:viewer")).isEmpty();
        assertThat(roleMenuNames("withdrawal:manager")).containsExactlyInAnyOrder(
                "Customer", "Withdrawal", "WithdrawalApprove", "WithdrawalReject",
                "WithdrawalTransfer", "WithdrawalTransferSucceeded",
                "WithdrawalTransferFailed", "WithdrawalTransferAcknowledged",
                "WithdrawalRecipient", "WithdrawalTerminate",
                "ProviderCallbackLog", "ProviderCallbackPayload",
                "PaymentTransactionData", "WithdrawalRemark");
        assertThat(roleMenuNames("business-setting:manager")).containsExactlyInAnyOrder(
                "System", "RegSetting", "RegSettingUpdate", "SettingLog",
                "PaymentSetting", "PaymentSettingUpdate",
                "WithdrawalSetting", "WithdrawalSettingUpdate",
                "WorkSetting", "WorkSettingUpdate",
                "ReferralLevelSetting", "ReferralLevelSettingUpdate",
                "CustomerSupportSetting", "CustomerSupportSettingUpdate");

        assertThat(adminRoleCodes("qi176531")).containsExactlyInAnyOrder(
                "admin",
                "customer:manager",
                "finance:manager",
                "content:manager",
                "market:manager",
                "business-setting:manager",
                "statistics:viewer");
        assertThat(adminRoleCodes("qi298743")).containsExactlyInAnyOrder(
                "admin",
                "customer:manager",
                "deposit:manager",
                "withdrawal:manager",
                "statistics:viewer");
        assertOperationsAdminScope();
        assertThat(adminRoleCodes("admin")).contains(
                "deposit:manager",
                "withdrawal:manager",
                "business-setting:manager",
                "i18n:manager",
                "rbac:manager",
                "image:manager",
                "statistics:viewer");

        assertThat(jdbc.queryForList("""
                SELECT username
                  FROM sys_admin
                 WHERE username IN ('admin', 'qi176531', 'qi298743', 'qi1767643')
                   AND del = 0
                   AND home_path = '/dashboard'
                 ORDER BY username
                """, String.class)).containsExactly(
                        "admin", "qi176531", "qi1767643", "qi298743");

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        assertThat(encoder.matches("2VDx5wNHjyg", passwordHash("qi176531"))).isTrue();
        assertThat(encoder.matches("TAPA4ZMFqtA", passwordHash("qi298743"))).isTrue();
        assertThat(encoder.matches("vtKbN3pn8nQ2J4", passwordHash("qi1767643"))).isTrue();

        assertThat(jdbc.queryForList("""
                SELECT name
                  FROM az_menu
                 WHERE name IN (
                       'Customer',
                       'Finance',
                       'Content',
                       'MarketManagement',
                       'System')
                   AND pid = 0
                   AND del = 0
                 ORDER BY `order`
                """, String.class)).containsExactly(
                        "Customer", "Finance", "Content", "MarketManagement", "System");
        assertThat(jdbc.queryForList("""
                SELECT CONCAT(child.name, ':', parent.name, ':', child.path)
                  FROM az_menu child
                  JOIN az_menu parent ON parent.id = child.pid AND parent.del = 0
                 WHERE child.name IN ('CustomerList', 'Deposit', 'Withdrawal')
                   AND child.del = 0
                """, String.class)).containsExactlyInAnyOrder(
                        "CustomerList:Customer:/customer/list",
                        "Deposit:Customer:/customer/deposit",
                        "Withdrawal:Customer:/customer/withdrawal");

        assertThat(activeDuplicateCount("az_user_role", "user_id, role_id")).isZero();
        assertThat(activeDuplicateCount("az_role_permission", "role_id, permission_id")).isZero();
        assertThat(activeDuplicateCount("az_role_menu", "role_id, menu_id")).isZero();

        jdbc.update("""
                UPDATE sys_admin
                   SET password = 'operator-managed-hash',
                       nickname = 'Operator Managed',
                       status = 0,
                       del = 1
                 WHERE username = 'qi176531'
                """);
        jdbc.update("""
                UPDATE az_user user
                  JOIN sys_admin admin ON admin.user_id = user.id
                   SET user.del = 1
                 WHERE admin.username = 'qi176531'
                """);

        runDeploymentScript("20_admin_operations.sql");

        assertThat(jdbc.queryForMap("""
                SELECT password, nickname, status, del
                  FROM sys_admin
                 WHERE username = 'qi176531'
                """)).containsEntry("password", "operator-managed-hash")
                .containsEntry("nickname", "Operator Managed")
                .containsEntry("status", true)
                .containsEntry("del", 0);
        assertThat(jdbc.queryForObject("""
                SELECT user.del
                  FROM az_user user
                  JOIN sys_admin admin ON admin.user_id = user.id
                 WHERE admin.username = 'qi176531'
                """, Integer.class)).isZero();
    }

    private void assertOperationsAdminScope() {
        assertThat(rolePermissionCodes("customer-ledger:viewer")).containsExactly(
                "POST:/customer-ledger-admin/page");
        assertThat(rolePermissionCodes("deposit:operator")).containsExactlyInAnyOrder(
                "POST:/deposit-admin/page",
                "POST:/deposit-admin/info/{transactionNo}",
                "POST:/deposit-admin/complete/{transactionNo}",
                "POST:/deposit-admin/query-order/{transactionNo}",
                "POST:/provider-callback-log/page",
                "POST:/provider-callback-log/payload/{id}",
                "POST:/payment-transaction/data/{id}");
        assertThat(roleMenuNames("deposit:operator")).containsExactlyInAnyOrder(
                "Customer", "Deposit", "DepositComplete",
                "ProviderCallbackLog", "ProviderCallbackPayload",
                "PaymentTransactionData");
        assertThat(roleMenuNames("customer-ledger:viewer")).containsExactlyInAnyOrder(
                "Finance", "Ledger");
        assertThat(adminRoleCodes("qi1767643")).containsExactlyInAnyOrder(
                "admin",
                "customer:manager",
                "content:manager",
                "market:manager",
                "business-setting:manager",
                "deposit:operator",
                "payment-channel:viewer",
                "withdrawal:manager",
                "customer-ledger:viewer",
                "statistics:viewer");
        assertThat(adminPermissionCodes("qi1767643")).contains(
                "POST:/payment-channel/list",
                "POST:/withdrawal-admin/pending-count",
                "POST:/withdrawal-admin/transfer-channels/{id}",
                "POST:/customer-ledger-admin/page"
        ).doesNotContain(
                "POST:/payment-channel/info/{id}",
                "POST:/payment-channel/create",
                "POST:/payment-channel/update/{id}",
                "POST:/payment-channel/query-mch-balance/{id}",
                "POST:/deposit-amount-option/list",
                "POST:/deposit-amount-option/create",
                "POST:/deposit-amount-option/update/{optionId}",
                "POST:/deposit-amount-option/remove/{optionId}",
                "POST:/payment-bank/list",
                "POST:/payment-bank/page",
                "POST:/payment-bank/create",
                "POST:/payment-bank/update/{id}",
                "POST:/payment-bank/import",
                "POST:/withdrawal-amount-option/list",
                "POST:/withdrawal-amount-option/create",
                "POST:/withdrawal-amount-option/update/{optionId}",
                "POST:/withdrawal-amount-option/remove/{optionId}");
        assertThat(adminMenuNames("qi1767643")).contains(
                "Deposit", "Withdrawal", "Ledger"
        ).doesNotContain(
                "PaymentChannel", "DepositAmount", "PaymentBank", "WithdrawalAmount");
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
                """, String.class, username);
    }

    private List<String> adminPermissionCodes(String username) {
        return jdbc.queryForList("""
                SELECT DISTINCT permission.code
                  FROM sys_admin admin
                  JOIN az_user_role user_role
                    ON user_role.user_id = admin.user_id
                   AND user_role.del = 0
                  JOIN az_role role
                    ON role.id = user_role.role_id
                   AND role.del = 0
                  JOIN az_role_permission role_permission
                    ON role_permission.role_id = role.id
                   AND role_permission.del = 0
                  JOIN az_permission permission
                    ON permission.id = role_permission.permission_id
                   AND permission.del = 0
                 WHERE admin.username = ?
                   AND admin.del = 0
                """, String.class, username);
    }

    private List<String> adminMenuNames(String username) {
        return jdbc.queryForList("""
                SELECT DISTINCT menu.name
                  FROM sys_admin admin
                  JOIN az_user_role user_role
                    ON user_role.user_id = admin.user_id
                   AND user_role.del = 0
                  JOIN az_role role
                    ON role.id = user_role.role_id
                   AND role.del = 0
                  JOIN az_role_menu role_menu
                    ON role_menu.role_id = role.id
                   AND role_menu.del = 0
                  JOIN az_menu menu
                    ON menu.id = role_menu.menu_id
                   AND menu.del = 0
                 WHERE admin.username = ?
                   AND admin.del = 0
                """, String.class, username);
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
                  ) duplicate_binding
                """.formatted(columns, table, columns), Integer.class);
    }

    private String passwordHash(String username) {
        return jdbc.queryForObject("""
                SELECT password
                  FROM sys_admin
                 WHERE username = ?
                   AND del = 0
                """, String.class, username);
    }

    private Map<String, Integer> tableRowCounts() {
        Map<String, Integer> rowCounts = new LinkedHashMap<>();
        for (String table : jdbc.queryForList("""
                SELECT table_name
                  FROM information_schema.tables
                 WHERE table_schema = DATABASE()
                   AND table_type = 'BASE TABLE'
                 ORDER BY table_name
                """, String.class)) {
            rowCounts.put(table, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM `" + table + "`", Integer.class));
        }
        return rowCounts;
    }

    private List<String> columnNames(String table) {
        return jdbc.queryForList("""
                SELECT column_name
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = ?
                 ORDER BY ordinal_position
                """, String.class, table);
    }

    private List<String> indexNames(String table) {
        return jdbc.queryForList("""
                SELECT DISTINCT index_name
                  FROM information_schema.statistics
                 WHERE table_schema = DATABASE()
                   AND table_name = ?
                """, String.class, table);
    }

    private List<String> roleMenuNames(String roleCode) {
        return jdbc.queryForList("""
                SELECT menu.name
                  FROM az_role role
                  JOIN az_role_menu binding
                    ON binding.role_id = role.id
                   AND binding.del = 0
                  JOIN az_menu menu
                    ON menu.id = binding.menu_id
                   AND menu.del = 0
                 WHERE role.code = ?
                   AND role.del = 0
                """, String.class, roleCode);
    }

    private Map<String, Integer> roleMenuRowCounts() {
        Map<String, Integer> rowCounts = new LinkedHashMap<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT CONCAT(role.code, ':', menu.name) binding,
                       COUNT(*) row_count
                  FROM az_role_menu binding
                  JOIN az_role role ON role.id = binding.role_id
                  JOIN az_menu menu ON menu.id = binding.menu_id
                 GROUP BY role.code, menu.name
                 ORDER BY role.code, menu.name
                """)) {
            rowCounts.put((String) row.get("binding"), ((Number) row.get("row_count")).intValue());
        }
        return rowCounts;
    }

    private List<String> rolePermissionCodes(String roleCode) {
        return jdbc.queryForList("""
                SELECT permission.code
                  FROM az_role role
                  JOIN az_role_permission binding
                    ON binding.role_id = role.id
                   AND binding.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id
                   AND permission.del = 0
                 WHERE role.code = ?
                   AND role.del = 0
                """, String.class, roleCode);
    }

    private List<String> keepAliveMenuNames() {
        return jdbc.queryForList("""
                SELECT name
                  FROM az_menu
                 WHERE keep_alive = 1
                   AND del = 0
                 ORDER BY name
                """, String.class);
    }

    private void runDeploymentScripts() {
        for (String script : DEPLOYMENT_SCRIPTS) {
            runDeploymentScript(script);
        }
    }

    private void runDeploymentScript(String script) {
        new ResourceDatabasePopulator(
                new ClassPathResource("sql/schema/" + script)
        ).execute(dataSource);
    }

}
