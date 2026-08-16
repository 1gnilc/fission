package com.gnilc.novum.finance.schema;

import com.gnilc.novum.support.SystemTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@Testcontainers
@SuppressWarnings("resource")
class CustomerFinanceSchemaIT {
    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse(
            System.getProperty("app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("novum_customer_finance_schema_test")
            .withUsername("test")
            .withPassword("test")
            .withCommand("--log-bin-trust-function-creators=1");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createBaseline() {
        dropSchema();
        for (int index = 1; index <= 10; index++) {
            runScript(String.format("sql/schema/%02d_%s.sql", index, scriptName(index)));
        }
    }

    @Test
    void financeSchemaInitializesCanonicalSettingWithoutAuditLog() {
        runScript("sql/schema/11_customer_finance.sql");

        assertThat(jdbc.queryForObject(
                "SELECT value FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT'",
                String.class)).isEqualTo("0.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_setting_log", Integer.class))
                .isZero();
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_setting (name, value)
                VALUES ('REG_GIFT_AMOUNT', '1.00')
                """)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void financeSchemaMigratesTheLegacyRegGiftSettingAndAuditLog() {
        runScript("sql/schema/11_customer_finance.sql");
        jdbc.update("DELETE FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT'");
        jdbc.update("INSERT INTO nv_setting (name, value) VALUES ('REGISTRATION_GIFT_AMOUNT', '18.75')");
        jdbc.update("""
                INSERT INTO nv_setting_log (
                    create_time, name, old_value, new_value, admin_id
                ) VALUES (UTC_TIMESTAMP(6), 'REGISTRATION_GIFT_AMOUNT', '0.00', '18.75', 1)
                """);

        runScript("sql/schema/11_customer_finance.sql");

        assertThat(jdbc.queryForObject(
                "SELECT value FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT'",
                String.class)).isEqualTo("18.75");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_setting WHERE name = 'REGISTRATION_GIFT_AMOUNT'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_setting_log WHERE name = 'REG_GIFT_AMOUNT'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void customerAndLedgerAmountsUseFixedTwoDecimalStorage() {
        runScript("sql/schema/11_customer_finance.sql");

        assertThat(decimalDefinition("nv_customer", "balance"))
                .containsEntry("numeric_precision", 19L)
                .containsEntry("numeric_scale", 2L);
        assertThat(decimalDefinition("nv_customer_ledger", "amount"))
                .containsEntry("numeric_precision", 19L)
                .containsEntry("numeric_scale", 2L);
        assertThat(decimalDefinition("nv_customer_ledger", "balance_after"))
                .containsEntry("numeric_precision", 19L)
                .containsEntry("numeric_scale", 2L);
    }

    @Test
    void ledgerUsesStringReferencesAndAllowsDifferentTypesForOneReference() {
        runScript("sql/schema/11_customer_finance.sql");
        seedCustomer();

        assertThat(columnDefinition("nv_customer_ledger", "ref"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "NO");
        insertLedger("REGISTRATION_GIFT", "41");
        assertThatThrownBy(() -> insertLedger("REGISTRATION_GIFT", "41"))
                .isInstanceOf(RuntimeException.class);
        insertLedger("DEPOSIT", "PT20260814010203004123456");

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger", Integer.class))
                .isEqualTo(2);
    }

    @Test
    void settingLogsAndLedgerEntriesRejectMutation() {
        runScript("sql/schema/11_customer_finance.sql");
        seedCustomer();
        jdbc.update("""
                INSERT INTO nv_setting_log (
                    create_time, name, old_value, new_value, admin_id
                ) VALUES (UTC_TIMESTAMP(6), 'REG_GIFT_AMOUNT', '0.00', '1.00', 1)
                """);
        insertLedger("REGISTRATION_GIFT", "41");

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE nv_setting_log SET new_value = '2.00'"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM nv_setting_log"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE nv_customer_ledger SET remark = 'changed'"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM nv_customer_ledger"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void depositSchemaCreatesDurableProviderAndBusinessRecordsWithoutGlobalRedirectOrigin() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");

        assertThat(decimalDefinition("nv_deposit_amount_option", "amount"))
                .containsEntry("numeric_precision", 19L)
                .containsEntry("numeric_scale", 2L);
        assertThat(decimalDefinition("nv_deposit", "principal"))
                .containsEntry("numeric_precision", 19L)
                .containsEntry("numeric_scale", 2L);
        assertThat(columnDefinition("nv_payment_transaction", "txn_id"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "NO");
        assertThat(columnDefinition("nv_payment_callback_log", "raw_body"))
                .containsEntry("data_type", "mediumtext")
                .containsEntry("is_nullable", "NO");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_setting WHERE name = 'PAYMENT_REDIRECT_ORIGINS'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.statistics
                 WHERE table_schema = database()
                   AND table_name = 'nv_payment_transaction'
                   AND index_name IN ('uk_payment_txn_id', 'uk_payment_deposit')
                """, Integer.class)).isEqualTo(2);
    }

    @Test
    void depositSchemaSeedsMissingAmountOptionsAndDisabledLocalMockChannelIdempotently() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");

        assertThat(depositAmounts()).containsExactly(
                new BigDecimal("3000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("30000.00"),
                new BigDecimal("90000.00"),
                new BigDecimal("250000.00"),
                new BigDecimal("800000.00"),
                new BigDecimal("2000000.00"),
                new BigDecimal("3000000.00"),
                new BigDecimal("4000000.00"),
                new BigDecimal("5000000.00"));
        assertThat(jdbc.queryForMap("""
                SELECT title, name, gateway, code, secret, min_amount, max_amount, status
                  FROM nv_deposit_channel
                 WHERE name = 'local-mock'
                """))
                .containsEntry("title", "Local Mock")
                .containsEntry("name", "local-mock")
                .containsEntry("gateway", "https://httpbin.org/anything")
                .containsEntry("code", "MOCK")
                .containsEntry("secret", "qBubptgoT3YBrRGVZNQ41ehc93ZXtBEHr")
                .containsEntry("min_amount", new BigDecimal("3000.00"))
                .containsEntry("max_amount", new BigDecimal("5000000.00"))
                .containsEntry("status", false);

        jdbc.update("DELETE FROM nv_deposit_amount_option WHERE amount = 3000.00");
        jdbc.update("""
                INSERT INTO nv_deposit_amount_option (create_time, amount)
                VALUES (UTC_TIMESTAMP(6), 1234.56)
                """);
        jdbc.update("""
                UPDATE nv_deposit_channel
                   SET title = 'Customized', status = 1
                 WHERE name = 'local-mock'
                """);

        runScript("sql/schema/13_customer_deposit.sql");

        assertThat(depositAmounts()).containsExactly(
                new BigDecimal("1234.56"),
                new BigDecimal("3000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("30000.00"),
                new BigDecimal("90000.00"),
                new BigDecimal("250000.00"),
                new BigDecimal("800000.00"),
                new BigDecimal("2000000.00"),
                new BigDecimal("3000000.00"),
                new BigDecimal("4000000.00"),
                new BigDecimal("5000000.00"));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_deposit_channel WHERE name = 'local-mock'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT title FROM nv_deposit_channel WHERE name = 'local-mock'",
                String.class)).isEqualTo("Customized");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_deposit_channel WHERE name = 'local-mock'",
                Boolean.class)).isTrue();
    }

    @Test
    void referralAndWithdrawalSchemaInitializeTheConfirmedDataFoundation() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        runScript("sql/schema/16_withdrawal_banks.sql");

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_referral_tier", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_withdrawal_bank", Integer.class)).isEqualTo(445);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_withdrawal_amount_option", Integer.class))
                .isEqualTo(10);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_setting
                 WHERE name IN (
                    'WITHDRAWAL_FEE_RATE', 'WITHDRAWAL_MIN_AMOUNT',
                    'WITHDRAWAL_MAX_AMOUNT', 'WITHDRAWAL_PROCESSING_START_TIME',
                    'WITHDRAWAL_PROCESSING_END_TIME'
                 )
                """, Integer.class)).isEqualTo(5);
        assertThat(columnDefinition("nv_customer", "ever_deposited"))
                .containsEntry("data_type", "tinyint")
                .containsEntry("is_nullable", "NO");
    }

    @Test
    void financePermissionsAreIdempotentAndKeepCustomerAdminAndPublicAccessSeparate() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/12_customer_operations.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        runScript("sql/schema/16_withdrawal_banks.sql");
        runScript("sql/schema/17_customer_finance_permissions.sql");
        runScript("sql/schema/17_customer_finance_permissions.sql");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_permission
                 WHERE code = 'POST:/payment/callback/{txnId}'
                   AND public_access = 1 AND del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id AND role.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id AND permission.del = 0
                 WHERE role.code = 'customer'
                   AND permission.code = 'POST:/withdrawal/submit'
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(rolePermissionCount(
                "finance:manager",
                "POST:/withdrawal-account/list"))
                .isZero();
        assertThat(rolePermissionCount(
                "finance:manager",
                "POST:/withdrawal-admin/page"))
                .isEqualTo(1);
        assertThat(rolePermissionCount(
                "customer:manager",
                "POST:/customer/balance/add"))
                .isEqualTo(1);
        assertThat(rolePermissionCount(
                "customer:manager",
                "POST:/customer/balance/deduct"))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE name IN ('Finance', 'Deposit', 'Withdrawal', 'Ledger')
                   AND del = 0
                """, Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE access_code LIKE '%:export' AND del = 0
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM (
                       SELECT message_key
                         FROM sys_i18n
                        WHERE message_key LIKE 'menu.finance.%'
                           OR message_key IN (
                              'menu.system.paymentSetting.title',
                              'menu.system.withdrawalSetting.title',
                              'menu.system.referralLevelSetting.title',
                              'menu.system.update',
                              'menu.customer.updateReferralTier',
                              'menu.customer.enableAutomaticTier',
                              'menu.customer.addBalance',
                              'menu.customer.deductBalance')
                        GROUP BY message_key
                       HAVING COUNT(DISTINCT locale) <> 4
                  ) incomplete_message
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu
                 WHERE access_code IN ('customer:balance:add', 'customer:balance:deduct')
                   AND del = 0
                """, Integer.class)).isEqualTo(2);
    }

    private int rolePermissionCount(String roleCode, String permissionCode) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id AND role.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id AND permission.del = 0
                 WHERE role.code = ?
                   AND permission.code = ?
                   AND binding.del = 0
                """, Integer.class, roleCode, permissionCode);
        return count == null ? 0 : count;
    }

    @Test
    void customerOperationRoutesAreIdempotentAndMigrateOldPermissions() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/12_customer_operations.sql");
        runScript("sql/schema/12_customer_operations.sql");

        assertThat(operationPermissionCount(
                "POST:/team-customer/overview",
                "POST:/team-customer/page",
                "GET:/customer/info/{id}"))
                .isEqualTo(3);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN (
                       'POST:/customer/payment-password/update',
                       'POST:/customer/payment-password/reset')
                   AND del = 0
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu
                 WHERE name = 'CustomerResetPaymentPassword'
                   AND access_code = 'customer:payment-password:reset'
                   AND del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id AND role.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id AND permission.del = 0
                 WHERE role.code = 'customer:manager'
                   AND permission.code = 'POST:/customer/payment-password/reset'
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_menu binding
                  JOIN az_role role ON role.id = binding.role_id AND role.del = 0
                  JOIN az_menu menu ON menu.id = binding.menu_id AND menu.del = 0
                 WHERE role.code = 'customer:manager'
                   AND menu.name = 'CustomerResetPaymentPassword'
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(1);

        jdbc.update("""
                UPDATE az_permission
                   SET code = CASE code
                       WHEN 'POST:/team-customer/overview' THEN 'GET:/customer/team/overview'
                       WHEN 'POST:/team-customer/page' THEN 'POST:/customer/team/members/page'
                       WHEN 'GET:/customer/info/{id}' THEN 'GET:/customer/{id}'
                       WHEN 'POST:/setting/reg' THEN 'GET:/setting/registration'
                       WHEN 'POST:/setting/reg/update' THEN 'POST:/setting/registration/update'
                   END,
                       name = CASE name
                       WHEN 'POST:/team-customer/overview' THEN 'GET:/customer/team/overview'
                       WHEN 'POST:/team-customer/page' THEN 'POST:/customer/team/members/page'
                       WHEN 'GET:/customer/info/{id}' THEN 'GET:/customer/{id}'
                       WHEN 'POST:/setting/reg' THEN 'GET:/setting/registration'
                       WHEN 'POST:/setting/reg/update' THEN 'POST:/setting/registration/update'
                   END,
                       target_identifier = CASE target_identifier
                       WHEN '/team-customer/overview' THEN '/customer/team/overview'
                       WHEN '/team-customer/page' THEN '/customer/team/members/page'
                       WHEN '/customer/info/{id}' THEN '/customer/{id}'
                       WHEN '/setting/reg' THEN '/setting/registration'
                       WHEN '/setting/reg/update' THEN '/setting/registration/update'
                   END
                 WHERE code IN (
                       'POST:/team-customer/overview',
                       'POST:/team-customer/page',
                       'GET:/customer/info/{id}',
                       'POST:/setting/reg',
                       'POST:/setting/reg/update')
                """);

        jdbc.update("""
                UPDATE az_menu
                   SET name = CASE name
                       WHEN 'RegSetting' THEN 'RegistrationSetting'
                       WHEN 'RegSettingUpdate' THEN 'RegistrationSettingUpdate'
                   END,
                       path = CASE path
                       WHEN '/system/reg-setting' THEN '/system/registration-setting'
                       ELSE path
                   END,
                       access_code = CASE access_code
                       WHEN 'setting:reg:update' THEN 'setting:registration:update'
                       ELSE access_code
                   END,
                       title = CASE title
                       WHEN 'menu.system.regSetting.title' THEN 'menu.system.registrationSetting.title'
                       WHEN 'menu.system.regSetting.update' THEN 'menu.system.registrationSetting.update'
                       ELSE title
                   END
                 WHERE name IN ('RegSetting', 'RegSettingUpdate')
                """);
        jdbc.update("""
                UPDATE sys_i18n
                   SET message_key = CASE message_key
                       WHEN 'menu.system.regSetting.title' THEN 'menu.system.registrationSetting.title'
                       WHEN 'menu.system.regSetting.update' THEN 'menu.system.registrationSetting.update'
                   END
                 WHERE message_key IN (
                       'menu.system.regSetting.title',
                       'menu.system.regSetting.update')
                """);

        runScript("sql/schema/12_customer_operations.sql");

        assertThat(operationPermissionCount(
                "POST:/team-customer/overview",
                "POST:/team-customer/page",
                "GET:/customer/info/{id}"))
                .isEqualTo(3);
        assertThat(operationPermissionCount(
                "GET:/customer/team/overview",
                "POST:/customer/team/members/page",
                "GET:/customer/{id}"))
                .isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN ('POST:/setting/reg', 'POST:/setting/reg/update')
                   AND del = 0
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN (
                       'GET:/setting/registration',
                       'POST:/setting/registration/update')
                   AND del = 0
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu
                 WHERE name IN ('RegSetting', 'RegSettingUpdate')
                   AND del = 0
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu
                 WHERE name IN ('RegistrationSetting', 'RegistrationSettingUpdate')
                   AND del = 0
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM sys_i18n
                 WHERE message_key IN (
                       'menu.system.regSetting.title',
                       'menu.system.regSetting.update')
                """, Integer.class)).isEqualTo(4);
    }

    @Test
    void customerOperationMenusReplaceTheRootPageWithACustomerCatalog() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/12_customer_operations.sql");

        jdbc.update("""
                UPDATE az_menu
                   SET type = 'menu',
                       component = '/customer/index'
                 WHERE name = 'Customer'
                """);
        jdbc.update("""
                INSERT INTO az_menu (
                    del, create_time, pid, type, status, name, path, component,
                    affix_tab, hide_in_menu, `order`, title, built_in
                ) VALUES
                    (0, UTC_TIMESTAMP(6), 0, 'catalog', 1, 'Finance', '/finance',
                     'BasicLayout', 0, 0, 999, 'menu.finance.title', 1)
                """);
        jdbc.update("""
                INSERT INTO az_menu (
                    del, create_time, pid, type, status, name, path, component,
                    affix_tab, hide_in_menu, `order`, title, built_in
                )
                SELECT 0, UTC_TIMESTAMP(6), id, 'menu', 1, 'DepositOperations',
                       '/finance/deposit-operations', '/finance/deposit-operations/index',
                       0, 0, 1, 'menu.finance.depositOperations.title', 1
                  FROM az_menu
                 WHERE name = 'Finance'
                """);

        runScript("sql/schema/12_customer_operations.sql");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu
                 WHERE name IN ('Finance', 'DepositOperations')
                   AND del = 0
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForMap("""
                SELECT pid, type, path, component, `order`, title
                  FROM az_menu
                 WHERE name = 'Customer'
                   AND del = 0
                """))
                .containsEntry("pid", 0L)
                .containsEntry("type", "catalog")
                .containsEntry("path", "/customer")
                .containsEntry("component", "BasicLayout")
                .containsEntry("order", 10)
                .containsEntry("title", "menu.customer.title");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu child
                  JOIN az_menu parent ON parent.id = child.pid
                 WHERE child.name = 'CustomerList'
                   AND child.path = '/customer/list'
                   AND child.component = '/customer/index'
                   AND child.del = 0
                   AND parent.name = 'Customer'
                   AND parent.type = 'catalog'
                   AND parent.del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu
                 WHERE name LIKE 'Customer_del_%'
                   AND type = 'menu'
                   AND del = 1
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_menu binding
                  JOIN az_role role ON role.id = binding.role_id
                  JOIN az_menu menu ON menu.id = binding.menu_id
                 WHERE role.code = 'customer:manager'
                   AND menu.name = 'System'
                   AND binding.del = 0
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_menu binding
                  JOIN az_role role ON role.id = binding.role_id
                  JOIN az_menu menu ON menu.id = binding.menu_id
                 WHERE role.code = 'customer:manager'
                   AND menu.name = 'Customer'
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM sys_i18n
                 WHERE message_key LIKE 'menu.system.customer.%'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM sys_i18n
                 WHERE message_key LIKE 'menu.customer.%'
                """, Integer.class)).isEqualTo(12);
    }

    private int operationPermissionCount(String first, String second, String third) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN (?, ?, ?)
                   AND del = 0
                """, Integer.class, first, second, third);
    }

    private java.util.Map<String, Object> columnDefinition(String table, String column) {
        return jdbc.queryForMap("""
                SELECT data_type, is_nullable
                  FROM information_schema.columns
                 WHERE table_schema = database()
                   AND table_name = ?
                   AND column_name = ?
                """, table, column);
    }

    private java.util.Map<String, Object> decimalDefinition(String table, String column) {
        return jdbc.queryForMap("""
                SELECT numeric_precision, numeric_scale
                  FROM information_schema.columns
                 WHERE table_schema = database()
                   AND table_name = ?
                   AND column_name = ?
                """, table, column);
    }

    private List<BigDecimal> depositAmounts() {
        return jdbc.queryForList(
                "SELECT amount FROM nv_deposit_amount_option ORDER BY amount",
                BigDecimal.class);
    }

    private void seedCustomer() {
        jdbc.update("INSERT INTO az_user (id, del, create_time) VALUES (41, 0, UTC_TIMESTAMP(6))");
        jdbc.update("""
                INSERT INTO nv_customer (
                    id, del, create_time, user_id, dial_code, phone, password, nickname,
                    status, invitation_code, reg_ip
                ) VALUES (
                    41, 0, UTC_TIMESTAMP(6), 41, '234', '8031234567', 'hash', 'Customer',
                    1, '123456', '127.0.0.1'
                )
                """);
    }

    private void insertLedger(String type, String ref) {
        jdbc.update("""
                INSERT INTO nv_customer_ledger (
                    create_time, customer_id, amount, direction, type, ref,
                    balance_before, balance_after, remark
                ) VALUES (
                    UTC_TIMESTAMP(6), 41, 1.00, 'INCOME', ?, ?, 0.00, 1.00, NULL
                )
                """, type, ref);
    }

    private void runScript(String path) {
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
    }

    private void dropSchema() {
        jdbc.execute("DROP TRIGGER IF EXISTS nv_setting_log_reject_update");
        jdbc.execute("DROP TRIGGER IF EXISTS nv_setting_log_reject_delete");
        jdbc.execute("DROP TRIGGER IF EXISTS nv_ledger_reject_update");
        jdbc.execute("DROP TRIGGER IF EXISTS nv_ledger_reject_delete");
        jdbc.execute("""
                DROP TABLE IF EXISTS
                    nv_withdrawal, nv_withdrawal_amount_option,
                    nv_withdrawal_account, nv_withdrawal_bank, nv_referral_tier,
                    nv_payment_callback_log, nv_payment_transaction, nv_deposit,
                    nv_deposit_amount_option, nv_deposit_channel,
                    nv_customer_ledger, nv_setting_log, nv_setting,
                    sys_image, nv_team_customer, nv_customer, sys_i18n, sys_admin,
                    az_role_menu, az_role_permission, az_user_role,
                    az_menu, az_permission, az_user, az_role
                """);
    }

    private static String scriptName(int index) {
        return switch (index) {
            case 1 -> "rbac";
            case 2 -> "admin";
            case 3 -> "framework_permissions";
            case 4 -> "rbac_permissions";
            case 5 -> "admin_permissions";
            case 6 -> "i18n";
            case 7 -> "rbac_admin";
            case 8 -> "customer";
            case 9 -> "customer_permissions";
            case 10 -> "image";
            default -> throw new IllegalArgumentException();
        };
    }
}
