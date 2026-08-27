package com.gnilc.fission.payment.migration;

import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@Testcontainers(disabledWithoutDocker = true)
@SuppressWarnings("resource")
class PaymentSubTransactionIncrementalMigrationIT {
    private static final String CHANGESET =
            "sql/changeset/260826-22f66143/"
                    + "03_payment_sub_transaction_and_financial_amount.sql";

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(
            DockerImageName.parse(System.getProperty(
                    "app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_payment_sub_transaction_migration_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createLegacySchema() throws Exception {
        runSql("""
                DROP TABLE IF EXISTS nv_provider_callback_log;
                DROP TABLE IF EXISTS nv_customer_product_ledger;
                DROP TABLE IF EXISTS nv_customer_product_order;
                DROP TABLE IF EXISTS nv_product;
                DROP TABLE IF EXISTS nv_withdrawal;
                DROP TABLE IF EXISTS nv_withdrawal_amount_option;
                DROP TABLE IF EXISTS nv_payment_provider_bank_code;
                DROP TABLE IF EXISTS nv_payment_transaction;
                DROP TABLE IF EXISTS nv_deposit;
                DROP TABLE IF EXISTS nv_deposit_amount_option;
                DROP TABLE IF EXISTS nv_payment_channel;
                DROP TABLE IF EXISTS nv_customer_ledger;
                DROP TABLE IF EXISTS nv_customer;

                CREATE TABLE nv_customer (
                    id bigint NOT NULL AUTO_INCREMENT,
                    balance decimal(19,2) NOT NULL DEFAULT 0.00,
                    deposit_total decimal(19,2) NOT NULL DEFAULT 0.00,
                    withdraw_total decimal(19,2) NOT NULL DEFAULT 0.00,
                    PRIMARY KEY (id)
                );
                CREATE TABLE nv_customer_ledger (
                    id bigint NOT NULL AUTO_INCREMENT,
                    create_time datetime(6) NOT NULL,
                    customer_id bigint NOT NULL,
                    amount decimal(19,2) NOT NULL,
                    direction varchar(16) NOT NULL,
                    type varchar(32) NOT NULL,
                    ref varchar(64) NOT NULL,
                    balance_before decimal(19,2) NOT NULL,
                    balance_after decimal(19,2) NOT NULL,
                    PRIMARY KEY (id),
                    UNIQUE KEY uk_customer_type_ref (customer_id, type, ref)
                );
                CREATE TABLE nv_payment_channel (
                    id bigint NOT NULL AUTO_INCREMENT,
                    provider varchar(32) NOT NULL,
                    provider_channel_code varchar(191) NOT NULL,
                    mch_id varchar(191) NOT NULL,
                    available_balance decimal(19,2) DEFAULT NULL,
                    PRIMARY KEY (id),
                    UNIQUE KEY uk_payment_channel_provider_code
                        (provider, provider_channel_code),
                    CONSTRAINT ck_payment_channel_provider CHECK (
                        provider IN ('nekpay', 'watchpay', 'suppay')
                    )
                );
                CREATE TABLE nv_deposit_amount_option (
                    id bigint NOT NULL AUTO_INCREMENT,
                    amount decimal(19,2) NOT NULL,
                    gift decimal(19,2) NOT NULL DEFAULT 0.00,
                    PRIMARY KEY (id)
                );
                CREATE TABLE nv_deposit (
                    id bigint NOT NULL AUTO_INCREMENT,
                    customer_id bigint NOT NULL,
                    principal decimal(19,2) NOT NULL,
                    gift decimal(19,2) NOT NULL,
                    credit decimal(19,2) NOT NULL,
                    status varchar(16) NOT NULL,
                    paid_time datetime(6) DEFAULT NULL,
                    PRIMARY KEY (id),
                    CONSTRAINT ck_deposit_credit CHECK (
                        credit = principal + gift
                    )
                );
                CREATE TABLE nv_payment_transaction (
                    id bigint NOT NULL AUTO_INCREMENT,
                    create_time datetime(6) NOT NULL,
                    type varchar(16) NOT NULL,
                    ref_id bigint NOT NULL,
                    operation varchar(16) NOT NULL,
                    transaction_no varchar(32) NOT NULL,
                    status varchar(16) NOT NULL,
                    amount decimal(19,2) NOT NULL,
                    provider_transaction_no varchar(191) DEFAULT NULL,
                    payment_channel_id bigint DEFAULT NULL,
                    provider varchar(32) DEFAULT NULL,
                    provider_channel_code varchar(191) DEFAULT NULL,
                    mch_id varchar(191) DEFAULT NULL,
                    endpoint varchar(512) DEFAULT NULL,
                    secret varchar(512) DEFAULT NULL,
                    completion_time datetime(6) DEFAULT NULL,
                    PRIMARY KEY (id),
                    CONSTRAINT ck_payment_transaction_provider CHECK (
                        provider IS NULL OR provider IN (
                            'nekpay', 'watchpay', 'suppay'
                        )
                    ),
                    CONSTRAINT ck_payment_snapshot CHECK (
                        (payment_channel_id IS NULL AND provider IS NULL
                            AND provider_channel_code IS NULL
                            AND mch_id IS NULL AND endpoint IS NULL
                            AND secret IS NULL)
                        OR (payment_channel_id IS NOT NULL
                            AND provider IS NOT NULL
                            AND provider_channel_code IS NOT NULL
                            AND mch_id IS NOT NULL AND endpoint IS NOT NULL
                            AND secret IS NOT NULL)
                    )
                );
                CREATE TABLE nv_payment_provider_bank_code (
                    id bigint NOT NULL AUTO_INCREMENT,
                    provider varchar(32) NOT NULL,
                    PRIMARY KEY (id),
                    CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
                        provider IN ('nekpay', 'watchpay', 'suppay')
                    )
                );
                CREATE TABLE nv_withdrawal_amount_option (
                    id bigint NOT NULL AUTO_INCREMENT,
                    amount decimal(19,2) NOT NULL,
                    PRIMARY KEY (id),
                    CONSTRAINT ck_withdrawal_amount_option CHECK (amount > 0)
                );
                CREATE TABLE nv_withdrawal (
                    id bigint NOT NULL AUTO_INCREMENT,
                    amount decimal(19,2) NOT NULL,
                    fee decimal(19,2) NOT NULL,
                    net_amount decimal(19,2) NOT NULL,
                    PRIMARY KEY (id),
                    CONSTRAINT ck_withdrawal_amount CHECK (amount > 0),
                    CONSTRAINT ck_withdrawal_fee CHECK (fee >= 0),
                    CONSTRAINT ck_withdrawal_net CHECK (
                        net_amount > 0 AND net_amount = amount - fee
                    )
                );
                CREATE TABLE nv_product (
                    id bigint NOT NULL AUTO_INCREMENT,
                    amount decimal(12,2) NOT NULL,
                    PRIMARY KEY (id)
                );
                CREATE TABLE nv_customer_product_order (
                    id bigint NOT NULL AUTO_INCREMENT,
                    amount decimal(12,2) NOT NULL,
                    earned_amount decimal(19,2) NOT NULL DEFAULT 0.00,
                    earning_balance decimal(19,2) NOT NULL DEFAULT 0.00,
                    last_earning decimal(12,2) NOT NULL DEFAULT 0.00,
                    PRIMARY KEY (id)
                );
                CREATE TABLE nv_customer_product_ledger (
                    id bigint NOT NULL AUTO_INCREMENT,
                    amount decimal(19,2) NOT NULL,
                    PRIMARY KEY (id)
                );
                CREATE TABLE nv_provider_callback_log (
                    id bigint NOT NULL AUTO_INCREMENT,
                    payment_transaction_id bigint NOT NULL,
                    transaction_no varchar(32) NOT NULL,
                    result varchar(32) NOT NULL,
                    PRIMARY KEY (id),
                    CONSTRAINT ck_provider_callback_result CHECK (
                        result IN (
                            'APPLIED', 'DUPLICATE', 'INVALID',
                            'OUTCOME_CONFLICT', 'PROCESSING_FAILED'
                        )
                    )
                );
                """);
        runSql("""
                INSERT INTO nv_customer (id, balance, deposit_total, withdraw_total)
                VALUES (1, 105.00, 100.00, 0.00);
                INSERT INTO nv_deposit (
                    id, customer_id, principal, gift, credit, status, paid_time
                ) VALUES (
                    10, 1, 100.00, 5.00, 105.00, 'PAID',
                    '2026-08-25 01:00:00'
                );
                INSERT INTO nv_payment_transaction (
                    id, create_time, type, ref_id, operation, transaction_no,
                    status, amount, provider_transaction_no,
                    completion_time
                ) VALUES (
                    20, '2026-08-25 00:00:00', 'DEPOSIT', 10, 'COLLECTION',
                    'PT-MIGRATION-1', 'COMPLETED', 100.00, 'PROVIDER-1',
                    '2026-08-25 01:00:00'
                );
                INSERT INTO nv_customer_ledger (
                    create_time, customer_id, amount, direction, type, ref,
                    balance_before, balance_after
                ) VALUES
                    ('2026-08-25 01:00:00', 1, 100.00, 'INCOME', 'DEPOSIT',
                     'PT-MIGRATION-1', 0.00, 100.00),
                    ('2026-08-25 01:00:00', 1, 5.00, 'INCOME', 'DEPOSIT_GIFT',
                     'PT-MIGRATION-1', 100.00, 105.00);
                INSERT INTO nv_provider_callback_log (
                    id, payment_transaction_id, transaction_no, result
                ) VALUES
                    (30, 20, 'PT-MIGRATION-1', 'APPLIED'),
                    (31, 20, 'PT-MIGRATION-1', 'OUTCOME_CONFLICT');
                """);
    }

    @Test
    void migratesAmountsSubTransactionsCallbackLinksAndBusinessReferences()
            throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(
                    new ClassPathResource(CHANGESET), StandardCharsets.UTF_8));
        }

        assertThat(decimalScale("nv_customer", "balance")).isEqualTo(6);
        assertThat(decimalScale("nv_deposit", "paid_amount")).isEqualTo(6);
        assertThat(jdbc.queryForObject(
                "SELECT paid_amount FROM nv_deposit WHERE id = 10",
                java.math.BigDecimal.class)).isEqualByComparingTo("100.000000");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_sub_transaction",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT payment_no FROM nv_payment_sub_transaction",
                String.class)).isEqualTo("PROVIDER-1");
        assertThat(jdbc.queryForList(
                "SELECT ref FROM nv_customer_ledger ORDER BY id",
                String.class)).containsOnly("10");
        assertThat(jdbc.queryForObject(
                "SELECT payment_sub_transaction_id "
                        + "FROM nv_provider_callback_log WHERE id = 30",
                Long.class)).isNotNull();
        assertThat(jdbc.queryForObject(
                "SELECT result FROM nv_provider_callback_log WHERE id = 31",
                String.class)).isEqualTo("CONFLICT");
        assertThat(jdbc.queryForObject(
                "SELECT payment_sub_transaction_id "
                        + "FROM nv_provider_callback_log WHERE id = 31",
                Long.class)).isNotNull();
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_withdrawal_amount_option (amount)
                VALUES (100.100000)
                """))
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .isInstanceOfSatisfying(SQLException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(3819);
                    assertThat(exception.getMessage())
                            .contains("ck_withdrawal_amount_option");
                });
    }

    private int decimalScale(String table, String column) {
        return jdbc.queryForObject("""
                SELECT numeric_scale
                FROM information_schema.columns
                WHERE table_schema = database()
                  AND table_name = ?
                  AND column_name = ?
                """, Integer.class, table, column);
    }

    private void runSql(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(
                    new ByteArrayResource(sql.getBytes(StandardCharsets.UTF_8)),
                    StandardCharsets.UTF_8));
        }
    }
}
