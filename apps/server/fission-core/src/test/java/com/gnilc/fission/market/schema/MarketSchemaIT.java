package com.gnilc.fission.market.schema;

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
class MarketSchemaIT {
    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse(
            System.getProperty("app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_market_schema_test")
            .withUsername("test")
            .withPassword("test")
            .withCommand("--log-bin-trust-function-creators=1");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createBaseline() {
        for (int index = 1; index <= 12; index++) {
            runScript(String.format("sql/schema/%02d_%s.sql", index, scriptName(index)));
        }
    }

    @Test
    void marketSchemaAllowsEqualPrioritiesAndEnforcesPositiveLimits() {
        runScript("sql/schema/19_market.sql");

        jdbc.update("""
                INSERT INTO nv_product_category
                    (del, create_time, name, code)
                VALUES (0, UTC_TIMESTAMP(6), 'Solar', 'SOLAR')
                """);
        jdbc.update("""
                INSERT INTO nv_product_category
                    (del, create_time, name, code)
                VALUES (0, UTC_TIMESTAMP(6), 'Device', 'device')
                """);
        assertThat(jdbc.queryForObject(
                "SELECT code FROM nv_product_category WHERE name = 'Device'", String.class))
                .isEqualTo("device");
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_product_category
                    (del, create_time, name, code)
                VALUES (0, UTC_TIMESTAMP(6), 'solar', 'SOLAR_2')
                """)).isInstanceOf(RuntimeException.class);

        Long categoryId = jdbc.queryForObject(
                "SELECT id FROM nv_product_category WHERE code = 'SOLAR'", Long.class);
        insertProduct(categoryId, "Solar One", 1);
        insertProduct(categoryId, "Solar Two", 1);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_product SET max_active_orders = 0"))
                .isInstanceOf(RuntimeException.class);

        Long customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE dial_code = '234' AND phone = '80666888'", Long.class);
        Long productId = jdbc.queryForObject(
                "SELECT id FROM nv_product WHERE name = 'Solar One'", Long.class);
        jdbc.update("""
                INSERT INTO nv_customer_product_order (
                    del, create_time, order_no, customer_id, product_id,
                    start_time, end_time, completed_days, amount,
                    earned_amount, earning_balance, last_earning, last_earning_date
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'ORDER-1', ?, ?, UTC_TIMESTAMP(6),
                    DATE_ADD(UTC_DATE(), INTERVAL 2 DAY), 0, 100.00,
                    0.00, 0.00, 0.00, NULL
                )
                """, customerId, productId);
        Long orderId = jdbc.queryForObject(
                "SELECT id FROM nv_customer_product_order WHERE order_no = 'ORDER-1'", Long.class);
        insertEarning(orderId, customerId, productId);
        assertThat(jdbc.queryForObject(
                "SELECT vip_bonus_amount FROM nv_customer_product_ledger WHERE order_id = ?",
                java.math.BigDecimal.class, orderId)).isZero();
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_customer_product_ledger SET vip_bonus_amount = amount + 1"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        jdbc.update("INSERT INTO nv_vip_level_rule (vip_level, experience_threshold) VALUES (1, 100)");
        assertThat(jdbc.queryForObject("SELECT vip_bonus_rate FROM nv_vip_level_rule WHERE vip_level = 1",
                java.math.BigDecimal.class)).isZero();
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_vip_level_rule SET vip_bonus_rate = 100.01"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);

        assertThatThrownBy(() -> insertEarning(orderId, customerId, productId))
                .isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.triggers
                 WHERE trigger_schema = database()
                   AND event_object_table = 'nv_customer_product_ledger'
                """, Integer.class)).isZero();
        assertThat(jdbc.update(
                "UPDATE nv_customer_product_ledger SET amount = 2.00"))
                .isEqualTo(1);
        assertThat(jdbc.update(
                "DELETE FROM nv_customer_product_ledger"))
                .isEqualTo(1);
    }

    @Test
    void marketPermissionsAndMenusAreIdempotent() {
        runScript("sql/schema/19_market.sql");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_permission
                WHERE code IN (
                    'POST:/market/category/create', 'POST:/market/category/update',
                    'POST:/market/category/remove/{id}', 'POST:/market/category/list',
                    'POST:/market/product/create', 'POST:/market/product/update',
                    'POST:/market/product/remove/{id}', 'POST:/market/product/page',
                    'POST:/market/product/list', 'POST:/market/product/summary',
                    'POST:/market/order/purchase',
                    'POST:/market/product/complete-work', 'POST:/market/order/transfer-out',
                    'POST:/market/order/page', 'POST:/market/ledger/page')
                  AND del = 0
                """, Integer.class)).isEqualTo(15);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                WHERE name IN (
                    'MarketManagement', 'ProductCategory', 'Product',
                    'ProductCategoryCreate', 'ProductCategoryUpdate', 'ProductCategoryRemove',
                    'ProductCreate', 'ProductUpdate', 'ProductRemove')
                  AND del = 0
                """, Integer.class)).isEqualTo(9);

        runScript("sql/schema/19_market.sql");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                WHERE name IN (
                    'MarketManagement', 'ProductCategory', 'Product',
                    'ProductCategoryCreate', 'ProductCategoryUpdate', 'ProductCategoryRemove',
                    'ProductCreate', 'ProductUpdate', 'ProductRemove')
                  AND del = 0
                """, Integer.class)).isEqualTo(9);
    }

    @Test
    void marketSchemaKeepsLookupIndexesWithoutDatabaseForeignKeys() {
        runScript("sql/schema/19_market.sql");

        assertThat(jdbc.queryForList("""
                SELECT constraint_name
                  FROM information_schema.referential_constraints
                 WHERE constraint_schema = DATABASE()
                   AND table_name IN (
                       'nv_product',
                       'nv_customer_product_order',
                       'nv_customer_product_ledger'
                   )
                 ORDER BY constraint_name
                """, String.class)).isEmpty();
        assertThat(jdbc.queryForList("""
                SELECT DISTINCT index_name
                  FROM information_schema.statistics
                 WHERE table_schema = DATABASE()
                   AND table_name IN (
                       'nv_product',
                       'nv_customer_product_order',
                       'nv_customer_product_ledger'
                   )
                   AND index_name <> 'PRIMARY'
                """, String.class)).contains(
                "idx_product_category",
                "idx_customer_product_order",
                "idx_customer_product_order_product",
                "idx_product_ledger_product",
                "uk_product_ledger_work");
    }

    private void insertProduct(Long categoryId, String name, int priority) {
        jdbc.update("""
                INSERT INTO nv_product (
                    del, create_time, category_id, name, image, period_days,
                    amount, daily_earning_rate, priority, status
                ) VALUES (0, UTC_TIMESTAMP(6), ?, ?, 'images/product.png', 30,
                          100.00, 1.00, ?, 'ENABLED')
                """, categoryId, name, priority);
    }

    private void insertEarning(Long orderId, Long customerId, Long productId) {
        jdbc.update("""
                INSERT INTO nv_customer_product_ledger (
                    del, create_time, order_id, order_no, customer_id,
                    product_id, type, amount, work_date
                ) VALUES (0, UTC_TIMESTAMP(6), ?, 'ORDER-1', ?, ?, 1, 1.00, UTC_DATE())
                """, orderId, customerId, productId);
    }

    private void runScript(String path) {
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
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
            case 11 -> "customer_finance";
            case 12 -> "customer_operations";
            default -> throw new IllegalArgumentException();
        };
    }
}
