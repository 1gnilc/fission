package com.gnilc.fission.customer.schema;

import com.gnilc.fission.support.SystemTestApplication;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@Testcontainers
@SuppressWarnings("resource")
class CustomerSchemaIT {
    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse(
            System.getProperty("app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("gnilc_customer_schema_test")
            .withUsername("test")
            .withPassword("test")
            .withCommand("--log-bin-trust-function-creators=1");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createRbacSchema() {
        dropSchema();
        runScript("sql/schema/01_rbac.sql");
    }

    @Test
    void customerSchemaCreatesTopLevelCustomerAndMandatoryRole() {
        runScript("sql/schema/02_admin.sql");
        runScript("sql/schema/08_customer.sql");

        assertThat(columnNames("nv_customer")).containsExactly(
                "id", "del", "create_time", "update_time", "user_id", "dial_code",
                "phone", "password", "payment_password", "nickname", "avatar", "email",
                "status", "real_customer", "agent", "balance", "compute_wallet_balance",
                "compute_earning_total", "daily_earning_rate_override",
                "deposit_total", "withdraw_total", "qualified_count",
                "ever_purchased_product", "vip_level", "vip_experience", "referral_tier", "auto_tier",
                "invitation_code", "referrer_id", "reg_ip",
                "reg_country_code", "reg_region", "reg_city", "active_ip",
                "active_country_code", "active_region", "active_city",
                "active_time");
        assertThat(indexNames("nv_customer")).containsExactlyInAnyOrder(
                "PRIMARY", "uk_phone_identity", "uk_user_id", "uk_invitation_code",
                "idx_referrer", "idx_status", "idx_customer_real_created");
        assertThat(jdbc.queryForObject("""
                SELECT column_default
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'real_customer'
                """, String.class)).isEqualTo("1");
        assertThat(jdbc.queryForObject("""
                SELECT column_default
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'agent'
                """, String.class)).isEqualTo("0");
        assertThat(jdbc.queryForObject("""
                SELECT column_default
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'auto_tier'
                """, String.class)).isEqualTo("0");
        assertThat(columnNames("nv_team_customer")).containsExactly(
                "id", "create_time", "customer_id", "team_customer_id", "level", "qualified");
        assertThat(indexNames("nv_team_customer")).containsExactlyInAnyOrder(
                "PRIMARY", "uk_team_customer", "uk_team_customer_level", "idx_customer_level");
        assertThat(columnNames("nv_customer_activity_hour")).containsExactly(
                "id", "create_time", "customer_id", "active_hour");
        assertThat(indexNames("nv_customer_activity_hour")).containsExactlyInAnyOrder(
                "PRIMARY", "uk_customer_activity_hour", "idx_customer_activity_hour");
        assertThat(count("nv_customer", "1 = 1")).isEqualTo(1);
        assertThat(jdbc.queryForMap("""
                SELECT dial_code, phone, nickname, invitation_code, referrer_id,
                       status, agent, active_time, del, password
                  FROM nv_customer
                 WHERE dial_code = '234' AND phone = '80666888'
                """))
                .containsEntry("dial_code", "234")
                .containsEntry("phone", "80666888")
                .containsEntry("nickname", "80666888")
                .containsEntry("invitation_code", "666888")
                .containsEntry("referrer_id", null)
                .containsEntry("status", true)
                .containsEntry("agent", false)
                .containsEntry("active_time", null)
                .containsEntry("del", 0)
                .containsEntry(
                        "password",
                        "$2a$10$4pdFGuDEbVtQW63i6pucoeH9qLq8NizXTdjjOZSa.VNsYU3BMqzPu");
        assertThat(count("az_role", "code = 'customer' AND del = 0 AND built_in = 1"))
                .isEqualTo(1);
        assertThat(customerRoleBindingCount()).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("""
                UPDATE nv_customer SET daily_earning_rate_override = 0.00
                """)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void customerSchemaIsIdempotentAndRestoresTopLevelCustomerAndRole() {
        runScript("sql/schema/08_customer.sql");
        Long customerUserId = jdbc.queryForObject("""
                SELECT user_id
                  FROM nv_customer
                 WHERE dial_code = '234'
                   AND phone = '80666888'
                """, Long.class);
        jdbc.update("""
                INSERT INTO az_user_role (
                    del, create_time, update_time, user_id, role_id
                )
                SELECT 1, UTC_TIMESTAMP(6), NULL, ?, id
                  FROM az_role
                 WHERE code = 'customer'
                """, customerUserId);
        jdbc.update("UPDATE az_role SET del = 1, built_in = 0 WHERE code = 'customer'");
        jdbc.update("UPDATE nv_customer SET agent = 1 WHERE user_id = ?", customerUserId);

        runScript("sql/schema/08_customer.sql");
        runScript("sql/schema/08_customer.sql");

        assertThat(count("az_role", "code = 'customer' AND del = 0 AND built_in = 1"))
                .isEqualTo(1);
        assertThat(count("nv_customer", "1 = 1")).isEqualTo(1);
        assertThat(count("nv_customer", "invitation_code = '666888' AND referrer_id IS NULL")).isEqualTo(1);
        assertThat(customerRoleBindingCount()).isEqualTo(1);
        assertThat(activeCustomerRoleBindingCount(customerUserId)).isEqualTo(1);
        assertThat(deletedCustomerRoleBindingCount(customerUserId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT agent FROM nv_customer WHERE user_id = ?",
                Boolean.class,
                customerUserId)).isTrue();
    }

    @Test
    void customerSchemaDoesNotReplaceExistingTopLevelInvitationCode() {
        runScript("sql/schema/08_customer.sql");
        jdbc.update("""
                UPDATE nv_customer
                   SET invitation_code = '123456'
                 WHERE dial_code = '234'
                   AND phone = '80666888'
                """);

        runScript("sql/schema/08_customer.sql");
        runScript("sql/schema/08_customer.sql");

        assertThat(jdbc.queryForObject("""
                SELECT invitation_code
                  FROM nv_customer
                 WHERE dial_code = '234'
                   AND phone = '80666888'
                """, String.class)).isEqualTo("123456");
    }

    @Test
    void customerSchemaRestoresOneActiveRoleBindingForEveryNonDeletedCustomer() {
        runScript("sql/schema/08_customer.sql");
        jdbc.update("""
                INSERT INTO az_user (id, del, create_time, update_time)
                VALUES (9001, 0, UTC_TIMESTAMP(6), NULL)
                """);
        jdbc.update("""
                INSERT INTO nv_customer (
                    id, del, create_time, update_time, user_id, dial_code, phone,
                    password, nickname, status, invitation_code, referrer_id, reg_ip,
                    reg_country_code, reg_region, reg_city
                ) VALUES (
                    9001, 0, UTC_TIMESTAMP(6), NULL, 9001, '234', '80669999',
                    'test-password-hash', 'disabled-customer', 0, '699999', NULL,
                    '127.0.0.1', 'unknown', 'unknown', 'unknown'
                )
                """);
        jdbc.update("""
                INSERT INTO az_user_role (
                    del, create_time, update_time, user_id, role_id
                )
                SELECT 1, UTC_TIMESTAMP(6), NULL, 9001, id
                  FROM az_role
                 WHERE code = 'customer'
                """);

        runScript("sql/schema/08_customer.sql");

        assertThat(activeCustomerRoleBindingCount(9001L)).isEqualTo(1);
        assertThat(deletedCustomerRoleBindingCount(9001L)).isEqualTo(1);

        runScript("sql/schema/08_customer.sql");

        assertThat(activeCustomerRoleBindingCount(9001L)).isEqualTo(1);
        assertThat(deletedCustomerRoleBindingCount(9001L)).isEqualTo(1);
    }

    @Test
    void customerPermissionsAreExactAndIdempotent() {
        runScript("sql/schema/08_customer.sql");
        runScript("sql/schema/09_customer_permissions.sql");
        runScript("sql/schema/09_customer_permissions.sql");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN (
                       'POST:/customer/login',
                       'POST:/customer/register',
                       'POST:/customer/refresh',
                       'POST:/customer/logout')
                   AND public_access = 1
                   AND built_in = 1
                """, Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code = 'GET:/customer/user-info'
                   AND public_access = 0
                   AND built_in = 1
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id
                  JOIN az_permission permission ON permission.id = binding.permission_id
                 WHERE role.code = 'customer'
                   AND permission.code = 'GET:/customer/user-info'
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_menu", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_role_menu", Integer.class)).isZero();
    }

    @Test
    void computeWalletUpgradePreservesExistingFundsAndInitializesOnlyTheNewSnapshots() {
        runScript("sql/schema/02_admin.sql");
        runScript("sql/schema/08_customer.sql");
        jdbc.update("UPDATE nv_customer SET balance = 123.456789");
        jdbc.execute("ALTER TABLE nv_customer DROP COLUMN compute_wallet_balance, DROP COLUMN compute_earning_total");
        runScript("sql/schema/upgrade/compute-wallet/2026-10-04-add-compute-wallet.sql");
        assertThat(jdbc.queryForObject("SELECT balance FROM nv_customer", java.math.BigDecimal.class))
                .isEqualByComparingTo("123.456789");
        assertThat(jdbc.queryForObject("SELECT compute_wallet_balance FROM nv_customer", java.math.BigDecimal.class))
                .isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT compute_earning_total FROM nv_customer", java.math.BigDecimal.class))
                .isEqualByComparingTo("0");
    }

    private java.util.List<String> columnNames(String table) {
        return jdbc.queryForList("""
                SELECT column_name
                  FROM information_schema.columns
                 WHERE table_schema = database()
                   AND table_name = ?
                 ORDER BY ordinal_position
                """, String.class, table);
    }

    private java.util.List<String> indexNames(String table) {
        return jdbc.queryForList("""
                SELECT DISTINCT index_name
                  FROM information_schema.statistics
                 WHERE table_schema = database()
                   AND table_name = ?
                """, String.class, table);
    }

    private int count(String table, String where) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + where, Integer.class);
    }

    private int customerRoleBindingCount() {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_user_role binding
                  JOIN nv_customer customer ON customer.user_id = binding.user_id
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE role.code = 'customer'
                   AND binding.del = 0
                """, Integer.class);
    }

    private int activeCustomerRoleBindingCount(Long userId) {
        return customerRoleBindingCount(userId, 0);
    }

    private int deletedCustomerRoleBindingCount(Long userId) {
        return customerRoleBindingCount(userId, 1);
    }

    private int customerRoleBindingCount(Long userId, int deleted) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_user_role binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE binding.user_id = ?
                   AND binding.del = ?
                   AND role.code = 'customer'
                """, Integer.class, userId, deleted);
    }

    private void runScript(String path) {
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
    }

    private void dropSchema() {
        jdbc.execute("""
                DROP TABLE IF EXISTS
                    nv_team_customer,
                    nv_customer,
                    sys_admin,
                    az_role_menu,
                    az_role_permission,
                    az_user_role,
                    az_menu,
                    az_permission,
                    az_user,
                    az_role
                """);
    }
}
