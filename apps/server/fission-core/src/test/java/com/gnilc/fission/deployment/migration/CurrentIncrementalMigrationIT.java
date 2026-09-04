package com.gnilc.fission.deployment.migration;

import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.jdbc.datasource.init.ScriptStatementFailedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CurrentIncrementalMigrationIT {
    private static final String BASELINE =
            "454dbbe6d2f1fd6c227d8eafb2ab929ad84f93d1";
    private static final List<String> KEEP_ALIVE_MENU_NAMES = List.of(
            "Admin", "Announcement", "Banner", "CustomerList", "Deposit",
            "DepositAmount", "I18nMessage", "Image", "Ledger", "Menu", "News",
            "PaymentBank", "PaymentChannel", "PaymentTransaction", "Permission",
            "Product", "ProductCategory", "Role", "SettingLog", "Withdrawal",
            "WithdrawalAmount");
    private static final List<String> CURRENT_SCHEMA_SCRIPTS = List.of(
            "01_rbac.sql", "02_admin.sql", "03_framework_permissions.sql",
            "04_rbac_permissions.sql", "05_admin_permissions.sql", "06_i18n.sql",
            "07_rbac_admin.sql", "08_customer.sql", "09_customer_permissions.sql",
            "10_image.sql", "11_customer_finance.sql",
            "12_customer_operations.sql", "13_customer_deposit.sql",
            "14_customer_referral.sql", "15_customer_withdrawal.sql",
            "16_payment_banks.sql", "17_customer_finance_permissions.sql",
            "18_content.sql", "19_market.sql", "20_admin_operations.sql");
    private static final List<String> CHANGESETS = List.of(
            "sql/changeset/260828-454dbbe6/"
                    + "00_customer_statistics_and_support.sql",
            "sql/changeset/260828-454dbbe6/"
                    + "01_payment_administration.sql",
            "sql/changeset/260828-454dbbe6/"
                    + "02_pending_work.sql",
            "sql/changeset/260828-454dbbe6/"
                    + "03_admin_list_keep_alive.sql");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @Test
    void upgradesTheDeclaredBaselineToTheCurrentSchemaAndAccessModel()
            throws Exception {
        for (String schemaScript : CURRENT_SCHEMA_SCRIPTS) {
            runScript("sql/schema/" + schemaScript);
        }
        runScript("sql/fixture/admin_capability_role_production_baseline.sql");
        restoreDeclaredBaseline();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM sys_admin
                 WHERE username IN (
                       'admin', 'qi176531', 'qi298743', 'qi1767643')
                   AND del = 0
                """, Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role
                 WHERE code = 'customer:manager' AND del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT remark FROM az_role
                 WHERE code = 'customer:manager' AND del = 0
                """, String.class))
                .isEqualTo("查询 Customer 并管理凭据和访问状态");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE name = 'CustomerList' AND del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(baselineConflicts()).isEmpty();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role
                 WHERE code IN ('finance:manager', 'withdrawal:manager')
                   AND del = 0
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE name IN (
                       'Finance', 'Customer',
                       'ProviderCallbackLog', 'ProviderCallbackPayload')
                   AND del = 0
                """, Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_permission
                 WHERE code IN (
                       'POST:/provider-callback-log/page',
                       'POST:/provider-callback-log/payload/{id}')
                   AND del = 0
                """, Integer.class)).isEqualTo(2);
        assertThat(paymentBaselineConflicts()).isEmpty();
        assertThat(keepAliveMenuNames()).isEmpty();

        for (String changeset : CHANGESETS) {
            ClassPathResource resource = new ClassPathResource(changeset);
            assertThat(resource.getContentAsString(StandardCharsets.UTF_8))
                    .contains("Baseline: " + BASELINE);
            if (changeset.endsWith("03_admin_list_keep_alive.sql")) {
                try (Connection connection = dataSource.getConnection()) {
                    try {
                        jdbc.update("""
                                UPDATE az_menu
                                   SET component = '/unexpected/component',
                                       keep_alive = 1
                                 WHERE name = 'PaymentChannel'
                                """);
                        assertThatThrownBy(() -> runScript(connection, resource))
                                .isInstanceOf(ScriptStatementFailedException.class);
                        assertThat(keepAliveMigrationIssues(connection))
                                .containsExactly(
                                        "MENU_COMPONENT_MISMATCH:PaymentChannel",
                                        "TARGET_ALREADY_EXISTS:PaymentChannel");
                        assertThat(keepAliveMenuNames()).containsExactly(
                                "PaymentChannel");
                        jdbc.update("""
                                UPDATE az_menu
                                   SET component = '/finance/payment-channel/index',
                                       keep_alive = 0
                                 WHERE name = 'PaymentChannel'
                                """);
                        runScript(connection, resource);
                    } finally {
                        dropKeepAliveMigrationTemporaryTables(connection);
                    }
                }
                continue;
            }
            runScript(resource);
        }

        assertThat(jdbc.queryForMap("""
                SELECT data_type, is_nullable, column_default
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'real_customer'
                """))
                .containsEntry("data_type", "tinyint")
                .containsEntry("is_nullable", "NO")
                .containsEntry("column_default", "1");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.tables
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer_activity_hour'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT value FROM nv_setting
                 WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES'
                """, String.class)).isEqualTo("[]");
        assertThat(rolePermissionCodes("statistics:viewer")).containsExactlyInAnyOrder(
                "POST:/statistics/overview", "POST:/statistics/range");
        assertThat(jdbc.queryForObject("""
                SELECT remark FROM az_role
                 WHERE code = 'customer:manager' AND del = 0
                """, String.class))
                .isEqualTo("查询 Customer 并管理凭据、访问状态和真实客户分类");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM sys_admin admin
                  JOIN az_user_role binding
                    ON binding.user_id = admin.user_id AND binding.del = 0
                  JOIN az_role role
                    ON role.id = binding.role_id AND role.del = 0
                 WHERE admin.username IN (
                       'admin', 'qi176531', 'qi298743', 'qi1767643')
                   AND admin.del = 0
                   AND admin.home_path = '/dashboard'
                   AND role.code = 'statistics:viewer'
                """, Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE name = 'Statistics' AND del = 0
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM sys_i18n
                 WHERE message_key = 'menu.statistics.title'
                """, Integer.class)).isZero();
        assertThat(rolePermissionCodes("finance:manager"))
                .contains(
                        "POST:/payment-transaction/page",
                        "POST:/withdrawal-admin/pending-count");
        assertThat(rolePermissionCodes("withdrawal:manager")).contains(
                "POST:/withdrawal-admin/pending-count",
                "POST:/provider-callback-log/page",
                "POST:/provider-callback-log/payload/{id}");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_permission binding
                  JOIN az_role role
                    ON role.id = binding.role_id AND role.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id
                   AND permission.del = 0
                 WHERE role.code IN (
                       'finance:manager', 'withdrawal:manager')
                   AND permission.code =
                       'POST:/withdrawal-admin/pending-count'
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForList("""
                SELECT CONCAT(child.name, ':', parent.name)
                  FROM az_menu child
                  JOIN az_menu parent ON parent.id = child.pid AND parent.del = 0
                 WHERE child.name IN (
                       'ProviderCallbackLog', 'ProviderCallbackPayload')
                   AND child.del = 0
                 ORDER BY child.name
                """, String.class)).containsExactly(
                        "ProviderCallbackLog:Customer",
                        "ProviderCallbackPayload:Customer");
        assertThat(indexNames("nv_payment_transaction")).contains(
                "idx_payment_provider_transaction_no", "idx_payment_initiated");
        assertThat(keepAliveMenuNames())
                .containsExactlyInAnyOrderElementsOf(KEEP_ALIVE_MENU_NAMES);
        try (Connection connection = dataSource.getConnection()) {
            try {
                assertThatThrownBy(() -> runScript(
                        connection,
                        new ClassPathResource(CHANGESETS.get(
                                CHANGESETS.size() - 1))))
                        .isInstanceOf(ScriptStatementFailedException.class);
            } finally {
                dropKeepAliveMigrationTemporaryTables(connection);
            }
        }
        assertThat(keepAliveMenuNames())
                .containsExactlyInAnyOrderElementsOf(KEEP_ALIVE_MENU_NAMES);
    }

    private void restoreDeclaredBaseline() {
        jdbc.update("""
                UPDATE az_role
                   SET remark = '查询 Customer 并管理凭据和访问状态'
                 WHERE code = 'customer:manager'
                """);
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
        jdbc.execute("""
                DELETE binding
                  FROM az_user_role binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE role.code = 'statistics:viewer'
                """);
        jdbc.execute("""
                DELETE binding
                  FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE role.code IN (
                       'statistics:viewer', 'customer:manager',
                       'finance:manager', 'withdrawal:manager')
                   AND binding.permission_id IN (
                       SELECT id FROM az_permission
                        WHERE code IN (
                              'POST:/customer/team/page',
                              'POST:/customer/real-customer/update',
                              'POST:/statistics/overview',
                              'POST:/statistics/range',
                              'POST:/payment-transaction/page',
                              'POST:/withdrawal-admin/pending-count',
                              'POST:/provider-callback-log/page',
                              'POST:/provider-callback-log/payload/{id}')
                   )
                   AND (
                       role.code <> 'finance:manager'
                       OR binding.permission_id IN (
                           SELECT id FROM az_permission
                            WHERE code IN (
                                  'POST:/payment-transaction/page',
                                  'POST:/withdrawal-admin/pending-count')
                       )
                   )
                """);
        jdbc.execute("""
                DELETE binding
                  FROM az_role_menu binding
                 WHERE binding.menu_id IN (
                       SELECT id FROM az_menu
                        WHERE name IN (
                              'CustomerUpdateRealCustomer',
                              'PaymentTransaction')
                   )
                    OR (
                       binding.role_id = (
                           SELECT id FROM az_role
                            WHERE code = 'withdrawal:manager'
                       )
                       AND binding.menu_id IN (
                           SELECT id FROM az_menu
                            WHERE name IN (
                                  'ProviderCallbackLog',
                                  'ProviderCallbackPayload')
                       )
                   )
                """);
        jdbc.execute("""
                UPDATE az_menu
                   SET pid = (SELECT id FROM (
                       SELECT id FROM az_menu
                        WHERE name = 'Deposit' AND del = 0 LIMIT 1
                   ) deposit_menu)
                 WHERE name IN ('ProviderCallbackLog', 'ProviderCallbackPayload')
                   AND del = 0
                """);
        jdbc.update("""
                DELETE FROM sys_i18n
                 WHERE message_key IN (
                       'menu.customer.updateRealCustomer',
                       'menu.finance.paymentTransaction.title')
                """);
        jdbc.update("""
                DELETE FROM az_menu
                 WHERE name IN (
                       'CustomerUpdateRealCustomer',
                       'PaymentTransaction')
                """);
        jdbc.update("""
                DELETE FROM az_permission
                 WHERE code IN (
                       'POST:/customer/team/page',
                       'POST:/customer/real-customer/update',
                       'POST:/statistics/overview',
                       'POST:/statistics/range',
                       'POST:/payment-transaction/page',
                       'POST:/withdrawal-admin/pending-count')
                """);
        jdbc.update("DELETE FROM az_role WHERE code = 'statistics:viewer'");
        jdbc.update("""
                UPDATE sys_admin
                   SET home_path = '/dashboard'
                 WHERE username IN (
                       'admin', 'qi176531', 'qi298743', 'qi1767643')
                """);
        jdbc.update("""
                DELETE FROM nv_setting
                 WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES'
                """);
        jdbc.execute("DROP TABLE nv_customer_activity_hour");
        jdbc.execute("""
                ALTER TABLE nv_customer
                    DROP INDEX idx_customer_real_created,
                    DROP COLUMN real_customer
                """);
        jdbc.execute("""
                ALTER TABLE nv_payment_sub_transaction
                    DROP INDEX idx_payment_sub_transaction_statistics
                """);
        jdbc.execute("""
                ALTER TABLE nv_withdrawal
                    DROP INDEX idx_withdrawal_paid_statistics
                """);
        jdbc.execute("""
                ALTER TABLE nv_customer_product_ledger
                    DROP INDEX idx_product_ledger_earning_statistics
                """);
        jdbc.execute("""
                ALTER TABLE nv_payment_transaction
                    DROP INDEX idx_payment_provider_transaction_no,
                    DROP INDEX idx_payment_initiated
                """);
        jdbc.execute("""
                ALTER TABLE nv_payment_provider_bank_code
                    DROP INDEX idx_payment_provider_bank_code_value
                """);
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

    private void runScript(String path) throws Exception {
        runScript(new ClassPathResource(path));
    }

    private void runScript(ClassPathResource resource) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            runScript(connection, resource);
        }
    }

    private void runScript(
            Connection connection, ClassPathResource resource) {
        ScriptUtils.executeSqlScript(connection, new EncodedResource(
                resource, StandardCharsets.UTF_8));
    }

    private void dropKeepAliveMigrationTemporaryTables(Connection connection) {
        ScriptUtils.executeSqlScript(connection, new ByteArrayResource("""
                DROP TEMPORARY TABLE IF EXISTS admin_list_keep_alive_migration_gate;
                DROP TEMPORARY TABLE IF EXISTS admin_list_keep_alive_migration_issue;
                DROP TEMPORARY TABLE IF EXISTS admin_list_keep_alive_target;
                """.getBytes(StandardCharsets.UTF_8)));
    }

    private List<String> keepAliveMigrationIssues(Connection connection)
            throws SQLException {
        List<String> issues = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT CONCAT(issue_type, ':', source_id)
                       FROM admin_list_keep_alive_migration_issue
                      ORDER BY issue_type, source_id
                     """)) {
            while (rows.next()) {
                issues.add(rows.getString(1));
            }
        }
        return issues;
    }

    private List<String> baselineConflicts() {
        return jdbc.queryForList("""
                SELECT target_name
                  FROM (
                    SELECT 'nv_customer.real_customer' AS target_name
                     WHERE EXISTS (
                           SELECT 1
                             FROM information_schema.columns
                            WHERE table_schema = DATABASE()
                              AND table_name = 'nv_customer'
                              AND column_name = 'real_customer')
                    UNION ALL
                    SELECT 'nv_customer_activity_hour'
                     WHERE EXISTS (
                           SELECT 1
                             FROM information_schema.tables
                            WHERE table_schema = DATABASE()
                              AND table_name = 'nv_customer_activity_hour')
                    UNION ALL
                    SELECT DISTINCT CONCAT(table_name, '.', index_name)
                      FROM information_schema.statistics
                     WHERE table_schema = DATABASE()
                       AND (
                           (table_name = 'nv_payment_sub_transaction'
                            AND index_name =
                                'idx_payment_sub_transaction_statistics')
                           OR (table_name = 'nv_withdrawal'
                               AND index_name =
                                   'idx_withdrawal_paid_statistics')
                           OR (table_name = 'nv_customer_product_ledger'
                               AND index_name =
                                   'idx_product_ledger_earning_statistics'))
                    UNION ALL
                    SELECT name FROM nv_setting
                     WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES'
                    UNION ALL
                    SELECT code FROM az_permission
                     WHERE code IN (
                           'POST:/customer/team/page',
                           'POST:/customer/real-customer/update',
                           'POST:/statistics/overview',
                           'POST:/statistics/range',
                           'POST:/withdrawal-admin/pending-count')
                    UNION ALL
                    SELECT code FROM az_role
                     WHERE code = 'statistics:viewer'
                    UNION ALL
                    SELECT name FROM az_menu
                     WHERE name = 'CustomerUpdateRealCustomer'
                    UNION ALL
                    SELECT message_key FROM sys_i18n
                     WHERE message_key = 'menu.customer.updateRealCustomer'
                  ) conflict
                 ORDER BY target_name
                """, String.class);
    }

    private List<String> paymentBaselineConflicts() {
        return jdbc.queryForList("""
                SELECT target_name
                  FROM (
                    SELECT code AS target_name FROM az_permission
                     WHERE code = 'POST:/payment-transaction/page'
                    UNION ALL
                    SELECT name FROM az_menu
                     WHERE name = 'PaymentTransaction'
                    UNION ALL
                    SELECT message_key FROM sys_i18n
                     WHERE message_key = 'menu.finance.paymentTransaction.title'
                    UNION ALL
                    SELECT DISTINCT CONCAT(table_name, '.', index_name)
                      FROM information_schema.statistics
                     WHERE table_schema = DATABASE()
                       AND (
                           (table_name = 'nv_payment_transaction'
                            AND index_name IN (
                                'idx_payment_provider_transaction_no',
                                'idx_payment_initiated'))
                           OR (table_name = 'nv_payment_provider_bank_code'
                               AND index_name =
                                   'idx_payment_provider_bank_code_value'))
                  ) conflict
                 ORDER BY target_name
                """, String.class);
    }

    private List<String> indexNames(String tableName) {
        return jdbc.queryForList("""
                SELECT DISTINCT index_name
                  FROM information_schema.statistics
                 WHERE table_schema = DATABASE()
                   AND table_name = ?
                """, String.class, tableName);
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
}
