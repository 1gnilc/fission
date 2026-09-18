package com.gnilc.fission.finance.schema;

import com.gnilc.fission.support.DatabaseSchemaTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 构造旧金额结构，验证历史迁移无损保留数据，并在存在不足一分的历史金额时拒绝迁移。 */
@Testcontainers
@SuppressWarnings("resource")
class MoneyMigrationIT {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.0")
            .withDatabaseName("fission_money_migration_test");
    private JdbcTemplate jdbc;

    /** 从当前空库结构构造旧六位金额列和旧子交易约束；该夹具不是对真实历史数据执行回退。 */
    @BeforeEach
    void prepareSixPlaceDatabase() throws Exception {
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword()));
        MockEnvironment environment = new MockEnvironment().withProperty("app.test.cleanup.enabled", "true");
        environment.setActiveProfiles("test");
        DatabaseSchemaTestSupport.dropAllTables(jdbc, environment);
        jdbc.execute("DROP PROCEDURE IF EXISTS migrate_money_to_cents");
        Resource[] scripts = new PathMatchingResourcePatternResolver().getResources("classpath*:sql/schema/*.sql");
        Arrays.sort(scripts, Comparator.comparing(Resource::getFilename));
        for (Resource script : scripts) DatabaseSchemaTestSupport.runMysqlScript(jdbc, script);
        List<String> columns = jdbc.queryForList("""
                SELECT CONCAT(TABLE_NAME, '.', COLUMN_NAME)
                FROM information_schema.columns WHERE table_schema = DATABASE()
                AND data_type = 'decimal' AND numeric_precision = 19 AND numeric_scale = 2
                """, String.class);
        assertThat(columns).hasSize(23);
        for (String column : columns) {
            String[] names = column.split("\\.");
            jdbc.execute("ALTER TABLE " + names[0] + " MODIFY " + names[1] + " DECIMAL(23,6) NOT NULL");
        }
        jdbc.execute("""
                ALTER TABLE nv_payment_sub_transaction
                DROP CHECK ck_payment_sub_transaction_provider_amount,
                DROP COLUMN provider_amount,
                DROP CHECK ck_payment_sub_transaction_amount,
                ADD CONSTRAINT ck_payment_sub_transaction_amount CHECK (amount > 0)
                """);
    }

    @Test
    void migratesLosslesslyAndPermitsZeroOnlyForSuccessfulCollections() {
        insert("INITIAL", "SUCCEEDED", "12.340000");
        migrate();
        assertThat(jdbc.queryForObject("SELECT provider_amount FROM nv_payment_sub_transaction", BigDecimal.class))
                .isEqualByComparingTo("12.34");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
                AND data_type = 'decimal' AND numeric_precision = 19 AND numeric_scale = 2
                """, Integer.class)).isEqualTo(23);
        jdbc.update("""
                INSERT INTO nv_payment_sub_transaction(create_time, transaction_no, payment_type, outcome, amount, provider_amount)
                VALUES (UTC_TIMESTAMP(6), 'zero', 'INITIAL', 'SUCCEEDED', 0.00, 0.0049)
                """);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_payment_sub_transaction(create_time, transaction_no, payment_type, outcome, amount, provider_amount)
                VALUES (UTC_TIMESTAMP(6), 'transfer', NULL, 'SUCCEEDED', 0.00, 1)
                """)).hasMessageContaining("ck_payment_sub_transaction_amount");
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_payment_sub_transaction(create_time, transaction_no, payment_type, outcome, amount, provider_amount)
                VALUES (UTC_TIMESTAMP(6), 'failed', 'INITIAL', 'FAILED', 0.00, 0.0049)
                """)).hasMessageContaining("ck_payment_sub_transaction_amount");
    }

    @Test
    void reportsAndBlocksNonzeroSubCentHistoryBeforeMutatingSchemaOrValues() throws Exception {
        insert("INITIAL", "SUCCEEDED", "12.345600");
        String query = new ClassPathResource("sql/migrations/20260911-money-preflight.sql")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(jdbc.queryForList(query)).hasSize(1);
        assertThatThrownBy(this::migrate).hasMessageContaining("Lossless money migration blocked");
        assertThat(jdbc.queryForObject("SELECT amount FROM nv_payment_sub_transaction", BigDecimal.class))
                .isEqualByComparingTo("12.3456");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
                AND table_name = 'nv_payment_sub_transaction' AND column_name = 'provider_amount'
                """, Integer.class)).isZero();
    }

    private void insert(String type, String outcome, String amount) {
        jdbc.update("""
                INSERT INTO nv_payment_sub_transaction(create_time, transaction_no, payment_type, outcome, amount)
                VALUES (UTC_TIMESTAMP(6), 'baseline', ?, ?, ?)
                """, type, outcome, new BigDecimal(amount));
    }

    private void migrate() {
        DatabaseSchemaTestSupport.runMysqlScript(jdbc,
                new ClassPathResource("sql/migrations/20260911-money-to-cents.sql"));
    }
}
