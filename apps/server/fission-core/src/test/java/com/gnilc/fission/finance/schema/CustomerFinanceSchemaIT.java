package com.gnilc.fission.finance.schema;

import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import java.util.Map;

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
            .withDatabaseName("fission_customer_finance_schema_test")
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
    void computeWalletTierUpgradePreservesTheSingleRateAuditAndLaterTierConfiguration() {
        runScript("sql/schema/11_customer_finance.sql");
        jdbc.update("INSERT INTO nv_setting (name, value) VALUES ('COMPUTE_WALLET_EARNING_RATE', '1.25')");
        jdbc.update("INSERT INTO nv_setting_log (create_time, name, old_value, new_value, admin_id) VALUES (UTC_TIMESTAMP(6), 'COMPUTE_WALLET_EARNING_RATE', '0.00', '1.25', 1)");
        String migration = "sql/schema/upgrade/compute-wallet/2026-10-05-add-earning-tiers.sql";
        runScript(migration);
        assertThat(jdbc.queryForObject("SELECT value FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", String.class))
                .isEqualTo("[{\"minimumBalance\":\"0.00\",\"dailyEarningRate\":\"1.25\"}]");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_RATE'", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT new_value FROM nv_setting_log WHERE name = 'COMPUTE_WALLET_EARNING_RATE'", String.class)).isEqualTo("1.25");
        jdbc.update("UPDATE nv_setting SET value = '[]' WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'");
        runScript(migration);
        runScript("sql/schema/20_compute_wallet.sql");
        assertThat(jdbc.queryForObject("SELECT value FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", String.class)).isEqualTo("[]");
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
    void customerAndLedgerAmountsUseSixDecimalStorage() {
        runScript("sql/schema/11_customer_finance.sql");

        assertThat(decimalDefinition("nv_customer", "balance"))
                .containsEntry("numeric_precision", 23L)
                .containsEntry("numeric_scale", 6L);
        assertThat(decimalDefinition("nv_customer_ledger", "amount"))
                .containsEntry("numeric_precision", 23L)
                .containsEntry("numeric_scale", 6L);
        assertThat(decimalDefinition("nv_customer_ledger", "balance_after"))
                .containsEntry("numeric_precision", 23L)
                .containsEntry("numeric_scale", 6L);
    }

    @Test
    void ledgerUsesBusinessReferencesWithoutOwningWorkflowIdempotency() {
        runScript("sql/schema/11_customer_finance.sql");
        seedCustomer();

        assertThat(columnDefinition("nv_customer_ledger", "ref"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "NO");
        insertLedger("REGISTRATION_GIFT", "41");
        insertLedger("REGISTRATION_GIFT", "41");
        insertLedger("DEPOSIT", "41");

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void settingLogsAndLedgerEntriesAllowMutationWithoutTriggers() {
        runScript("sql/schema/11_customer_finance.sql");
        seedCustomer();
        jdbc.update("""
                INSERT INTO nv_setting_log (
                    create_time, name, old_value, new_value, admin_id
                ) VALUES (UTC_TIMESTAMP(6), 'REG_GIFT_AMOUNT', '0.00', '1.00', 1)
                """);
        insertLedger("REGISTRATION_GIFT", "41");

        assertThat(triggerCount("nv_setting_log")).isZero();
        assertThat(triggerCount("nv_customer_ledger")).isZero();
        assertThat(jdbc.update("UPDATE nv_setting_log SET new_value = '2.00'"))
                .isEqualTo(1);
        assertThat(jdbc.update("UPDATE nv_customer_ledger SET remark = 'changed'"))
                .isEqualTo(1);
        assertThat(jdbc.update("DELETE FROM nv_setting_log")).isEqualTo(1);
        assertThat(jdbc.update("DELETE FROM nv_customer_ledger")).isEqualTo(1);
    }

    @Test
    void depositSchemaCreatesDurableProviderAndBusinessRecordsWithoutGlobalRedirectOrigin() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");

        assertThat(decimalDefinition("nv_deposit_amount_option", "amount"))
                .containsEntry("numeric_precision", 23L)
                .containsEntry("numeric_scale", 6L);
        assertThat(decimalDefinition("nv_deposit", "principal"))
                .containsEntry("numeric_precision", 23L)
                .containsEntry("numeric_scale", 6L);
        assertThat(columnDefinition("nv_payment_channel", "provider"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "NO");
        assertThat(columnDefinition("nv_payment_channel", "app_id"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "YES");
        assertThat(decimalDefinition("nv_deposit", "paid_amount"))
                .containsEntry("numeric_precision", 23L)
                .containsEntry("numeric_scale", 6L);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = database()
                  AND table_name = 'nv_deposit'
                  AND column_name = 'credit'
                """, Integer.class)).isZero();
        assertThat(columnDefinition("nv_payment_sub_transaction", "payment_no"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "YES");
        assertThat(columnDefinition("nv_payment_channel", "collection_channel_code"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "YES");
        assertThat(columnDefinition("nv_payment_transaction", "transaction_no"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "NO");
        assertThat(columnDefinition("nv_payment_transaction", "provider_bank_code"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "YES")
                .containsEntry("collation_name", "utf8mb4_bin");
        assertThat(columnDefinition("nv_payment_transaction", "request_data"))
                .containsEntry("data_type", "mediumtext")
                .containsEntry("is_nullable", "YES");
        assertThat(columnDefinition("nv_payment_transaction", "response_data"))
                .containsEntry("data_type", "mediumtext")
                .containsEntry("is_nullable", "YES");
        assertThat(columnDefinition("nv_provider_callback_log", "payload"))
                .containsEntry("data_type", "mediumtext")
                .containsEntry("is_nullable", "NO");
        assertThat(triggerCount("nv_provider_callback_log")).isZero();
        jdbc.update("""
                INSERT INTO nv_provider_callback_log (
                    create_time, payment_transaction_id, transaction_no, payload,
                    result, message, http_status
                ) VALUES (
                    UTC_TIMESTAMP(6), 1, 'PT20260821000000000000001', '{}',
                    'APPLIED', 'accepted', 200
                )
                """);
        assertThat(jdbc.update("""
                UPDATE nv_provider_callback_log
                   SET message = 'changed'
                """))
                .isEqualTo(1);
        assertThat(jdbc.update("DELETE FROM nv_provider_callback_log"))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_setting WHERE name = 'PAYMENT_REDIRECT_ORIGINS'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(DISTINCT index_name)
                  FROM information_schema.statistics
                 WHERE table_schema = database()
                   AND table_name = 'nv_payment_transaction'
                   AND index_name IN (
                       'uk_payment_transaction_no',
                       'idx_payment_reference_status',
                       'idx_payment_reference_created'
                   )
                """, Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.statistics
                 WHERE table_schema = database()
                   AND table_name = 'nv_payment_transaction'
                   AND index_name = 'uk_payment_transaction_ref'
                """, Integer.class)).isZero();
    }

    @Test
    void paymentTransactionSchemaFreezesProviderBankCodeOnlyForTransfers() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");

        assertThatThrownBy(() -> insertPaymentTransaction(
                "DEPOSIT", "COLLECTION", "PT-COLLECTION-CODE", "NGR044"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> insertPaymentTransaction(
                "WITHDRAWAL", "TRANSFER", "PT-TRANSFER-MISSING", null))
                .isInstanceOf(RuntimeException.class);
        assertThat(insertPaymentTransaction(
                "WITHDRAWAL", "TRANSFER", "PT-TRANSFER-CODE", "NGR044"))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT provider_bank_code
                  FROM nv_payment_transaction
                 WHERE transaction_no = 'PT-TRANSFER-CODE'
                """, String.class)).isEqualTo("NGR044");
    }

    @Test
    void fixedProviderEndpointUpgradePreservesSecretsAndTransactionDestinations() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        for (String column : List.of("collection", "transfer", "collection_order_query",
                "transfer_order_query", "mch_balance_query", "bank_list_query")) {
            jdbc.execute("ALTER TABLE nv_payment_channel ADD COLUMN " + column + "_endpoint varchar(512)");
        }
        for (String query : List.of("collection_order_query", "transfer_order_query", "mch_balance_query", "bank_list_query")) {
            jdbc.execute("ALTER TABLE nv_payment_channel ADD CONSTRAINT ck_payment_channel_" + query
                    + " CHECK ((" + query + "_endpoint IS NULL AND " + query + "_secret IS NULL) OR ("
                    + query + "_endpoint IS NOT NULL AND " + query + "_secret IS NOT NULL))");
        }
        jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id,
                    collection_endpoint, collection_secret, transfer_endpoint, transfer_secret,
                    collection_order_query_endpoint, collection_order_query_secret)
                VALUES (UTC_TIMESTAMP(6), 'Existing', 'nekpay', '520', '520', 'merchant',
                    'https://api.nekpayment.com/pay/web', 'collection-secret',
                    'https://api.nekpayment.com/pay/transfer', 'transfer-secret',
                    'https://api.nekpayment.com/query/order', 'independent-query-secret')
                """);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel", Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (create_time, type, ref_id, operation, transaction_no, status,
                    amount, initiated_at, callback_url, payment_channel_id, channel_title, provider,
                    provider_channel_code, provider_bank_code, mch_id, endpoint, secret)
                VALUES (UTC_TIMESTAMP(6), 'WITHDRAWAL', 1, 'TRANSFER', 'PT-OLD-DESTINATION', 'IN_PROGRESS', 100,
                    UTC_TIMESTAMP(6), 'https://callback.test', ?, 'Existing', 'nekpay', '520', '044',
                    'merchant', 'https://historical.provider.test/transfer', 'frozen-secret')
                """, channelId);
        String channelProjection = "SELECT id,title,provider,collection_channel_code,transfer_channel_code,mch_id,app_id,collection_secret,"
                + "transfer_secret,collection_order_query_secret,transfer_order_query_secret,mch_balance_query_secret,"
                + "bank_list_query_secret,priority,enabled,available_balance,create_time,update_time FROM nv_payment_channel";
        var channelsBefore = jdbc.queryForList(channelProjection);
        var transactionsBefore = jdbc.queryForList("SELECT * FROM nv_payment_transaction");
        runScript("sql/schema/upgrade/payment/2026-09-18-payment-provider-endpoints.sql");
        assertThat(jdbc.queryForList(channelProjection)).isEqualTo(channelsBefore);
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_transaction")).isEqualTo(transactionsBefore);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema=DATABASE() AND table_name='nv_payment_channel'
                  AND column_name LIKE '%endpoint'
                """, Integer.class)).isZero();
    }

    @Test
    void paymentChannelSchemaAcceptsSuppayAndKeepsConfigurationConstraints() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Query Contract', 'nekpay', '520', '520', 'merchant-1', 'collection-secret', 'transfer-secret', 1
                )
                """);
        Long channelId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE title = 'Query Contract'",
                Long.class);

        assertThat(jdbc.queryForObject(
                "SELECT priority FROM nv_payment_channel WHERE id = ?",
                Integer.class,
                channelId)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT collection_order_query_secret FROM nv_payment_channel WHERE id = ?",
                String.class,
                channelId)).isNull();
        assertThat(jdbc.queryForList("""
                SELECT data_type
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_payment_channel'
                   AND column_name IN (
                       'collection_secret',
                       'transfer_secret',
                       'collection_order_query_secret',
                       'transfer_order_query_secret',
                       'mch_balance_query_secret'
                   )
                """, String.class))
                .hasSize(5)
                .containsOnly("varchar");
        assertThat(jdbc.queryForList("""
                SELECT character_maximum_length
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_payment_channel'
                   AND column_name IN (
                       'collection_secret',
                       'transfer_secret',
                       'collection_order_query_secret',
                       'transfer_order_query_secret',
                       'mch_balance_query_secret'
                   )
                """, Long.class))
                .hasSize(5)
                .containsOnly(512L);
        assertThatThrownBy(() -> jdbc.update("""
                UPDATE nv_payment_channel
                   SET priority = -1
                 WHERE id = ?
                """, channelId)).isInstanceOf(RuntimeException.class);
        assertThat(jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Suppay Contract', 'suppay', 'SUP-1', 'SUP-1', 'merchant-2', 'collection-secret', 'transfer-secret', 1
                )
                """)).isEqualTo(1);
        Long suppayChannelId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE title = 'Suppay Contract'",
                Long.class);
        assertThat(jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no,
                    status, amount, initiated_at, callback_url,
                    payment_channel_id, channel_title, provider,
                    provider_channel_code, provider_bank_code, mch_id,
                    endpoint, secret
                ) VALUES (
                    UTC_TIMESTAMP(6), 'WITHDRAWAL', 1, 'TRANSFER',
                    'PT-SUPPAY-TRANSFER', 'FAILED', 1.00, UTC_TIMESTAMP(6),
                    'https://callback.test', ?, 'Suppay Contract', 'suppay',
                    'SUP-1', '044', 'merchant-2',
                    'https://provider.test/transfer', 'transfer-secret'
                )
                """, suppayChannelId)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void dxPayFreshAndUpgradedSchemasPreserveRowsAndRequireChannelCode(boolean upgrade) {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id,
                    collection_secret, transfer_secret)
                VALUES (UTC_TIMESTAMP(6), 'Existing', 'kakapay', '15002', '15002', 'merchant', 'secret', 'secret')
                """);
        var before = jdbc.queryForList("SELECT * FROM nv_payment_channel");
        if (upgrade) {
            for (String[] constraint : List.of(
                    new String[]{"nv_payment_channel", "ck_payment_channel_provider"},
                    new String[]{"nv_payment_transaction", "ck_payment_transaction_provider"},
                    new String[]{"nv_payment_provider_bank_code", "ck_payment_provider_bank_code_provider"})) {
                jdbc.execute("ALTER TABLE " + constraint[0] + " DROP CHECK " + constraint[1]
                        + ", ADD CONSTRAINT " + constraint[1]
                        + " CHECK (provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay'))");
            }
            runScript("sql/schema/upgrade/payment/2026-09-23-add-dxpay.sql");
        }
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_channel")).isEqualTo(before);
        jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id,
                    collection_secret, transfer_secret)
                VALUES (UTC_TIMESTAMP(6), 'DxPay', 'dxpay', 'NGN201', 'NGN201', 'merchant', 'secret', 'secret')
                """);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE provider='dxpay'", Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (create_time, type, ref_id, operation, transaction_no, status,
                    amount, initiated_at, callback_url, payment_channel_id, channel_title, provider, provider_channel_code,
                    mch_id, endpoint, secret)
                VALUES (UTC_TIMESTAMP(6), 'DEPOSIT', 1, 'COLLECTION', 'DX-SCHEMA', 'IN_PROGRESS', 100,
                    UTC_TIMESTAMP(6), 'https://callback.test', ?, 'DxPay', 'dxpay', 'NGN201',
                    'merchant', 'https://provider.test/create', 'secret')
                """, channelId);
        jdbc.update("INSERT INTO nv_payment_bank (create_time, name, symbol, enabled) VALUES (UTC_TIMESTAMP(6), 'ZENITH BANK', 'ZENITHBANK', 1)");
        Long bankId = jdbc.queryForObject("SELECT id FROM nv_payment_bank", Long.class);
        jdbc.update("INSERT INTO nv_payment_provider_bank_code (create_time, payment_bank_id, provider, bank_code)"
                + " VALUES (UTC_TIMESTAMP(6), ?, 'dxpay', 'NR0090')", bankId);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_payment_channel SET collection_channel_code=NULL WHERE id=?", channelId))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_payment_transaction SET app_id='unexpected' WHERE transaction_no='DX-SCHEMA'"))
                .isInstanceOf(RuntimeException.class);
        for (String table : List.of("nv_payment_channel", "nv_payment_transaction", "nv_payment_provider_bank_code")) {
            var rows = jdbc.queryForList("SELECT * FROM " + table + " ORDER BY id");
            runScript("sql/schema/upgrade/payment/2026-09-23-add-dxpay.sql");
            assertThat(jdbc.queryForList("SELECT * FROM " + table + " ORDER BY id")).isEqualTo(rows);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void allpayFreshAndUpgradedSchemasEnforceMerchantIdentityAndPreserveSnapshots(boolean upgrade) {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id,
                    collection_secret, transfer_secret)
                VALUES (UTC_TIMESTAMP(6), 'Existing', 'kakapay', '15002', '15002', 'merchant', 'secret', 'secret')
                """);
        var before = jdbc.queryForList("SELECT * FROM nv_payment_channel");
        if (upgrade) {
            for (String[] constraint : List.of(
                    new String[]{"nv_payment_channel", "ck_payment_channel_provider"},
                    new String[]{"nv_payment_transaction", "ck_payment_transaction_provider"},
                    new String[]{"nv_payment_provider_bank_code", "ck_payment_provider_bank_code_provider"})) {
                jdbc.execute("ALTER TABLE " + constraint[0] + " DROP CHECK " + constraint[1]
                        + ", ADD CONSTRAINT " + constraint[1]
                        + " CHECK (provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay', 'xingqiupay', 'dxpay'))");
            }
            jdbc.execute("ALTER TABLE nv_payment_channel DROP INDEX uk_payment_channel_allpay_mch");
            jdbc.execute("""
                    ALTER TABLE nv_payment_channel DROP CHECK ck_payment_channel_provider_configuration,
                    ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
                        (provider IN ('shpay', 'xingqiupay') AND collection_channel_code IS NULL
                            AND transfer_channel_code IS NULL AND app_id IS NOT NULL)
                        OR (provider NOT IN ('shpay', 'xingqiupay') AND collection_channel_code IS NOT NULL
                            AND transfer_channel_code IS NOT NULL AND app_id IS NULL))
                    """);
            jdbc.execute("""
                    ALTER TABLE nv_payment_transaction DROP CHECK ck_payment_snapshot_provider_configuration,
                    ADD CONSTRAINT ck_payment_snapshot_provider_configuration CHECK (
                        provider IS NULL OR (provider IN ('shpay', 'xingqiupay')
                            AND provider_channel_code IS NULL AND app_id IS NOT NULL)
                        OR (provider NOT IN ('shpay', 'xingqiupay')
                            AND provider_channel_code IS NOT NULL AND app_id IS NULL))
                    """);
            runScript("sql/schema/upgrade/payment/2026-10-04-add-allpay.sql");
        }
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_channel")).isEqualTo(before);
        jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id,
                    collection_secret, transfer_secret)
                VALUES (UTC_TIMESTAMP(6), 'Allpay', 'allpay', NULL, NULL, 'merchant', 'secret', 'secret')
                """);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE provider='allpay'", Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (create_time, type, ref_id, operation, transaction_no, status,
                    amount, initiated_at, callback_url, payment_channel_id, channel_title, provider, provider_channel_code,
                    mch_id, endpoint, secret)
                VALUES (UTC_TIMESTAMP(6), 'DEPOSIT', 1, 'COLLECTION', 'ALL-SCHEMA', 'IN_PROGRESS', 100,
                    UTC_TIMESTAMP(6), 'https://callback.test', ?, 'Allpay', 'allpay', NULL,
                    'merchant', 'https://provider.test/create', 'secret')
                """, channelId);
        jdbc.update("INSERT INTO nv_payment_bank (create_time, name, symbol, enabled) VALUES (UTC_TIMESTAMP(6), 'ZENITH BANK', 'ZENITHBANK', 1)");
        Long bankId = jdbc.queryForObject("SELECT id FROM nv_payment_bank", Long.class);
        jdbc.update("INSERT INTO nv_payment_provider_bank_code (create_time, payment_bank_id, provider, bank_code)"
                + " VALUES (UTC_TIMESTAMP(6), ?, 'allpay', '057')", bankId);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_payment_channel SET collection_channel_code='invented' WHERE id=?", channelId))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_payment_transaction SET app_id='unexpected' WHERE transaction_no='ALL-SCHEMA'"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, mch_id, collection_secret, transfer_secret)
                VALUES (UTC_TIMESTAMP(6), 'Duplicate merchant', 'allpay', 'merchant', 'secret', 'secret')
                """)).isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
        jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, mch_id, collection_secret, transfer_secret)
                VALUES (UTC_TIMESTAMP(6), 'Another merchant', 'allpay', 'another-merchant', 'secret', 'secret')
                """);
        for (String table : List.of("nv_payment_channel", "nv_payment_transaction", "nv_payment_provider_bank_code")) {
            var rows = jdbc.queryForList("SELECT * FROM " + table + " ORDER BY id");
            runScript("sql/schema/upgrade/payment/2026-10-04-add-allpay.sql");
            assertThat(jdbc.queryForList("SELECT * FROM " + table + " ORDER BY id")).isEqualTo(rows);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void xingQiuPaySupportsApplicationSnapshotsAndUpgradePreservesExistingData(boolean upgrade) {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret
                )
                VALUES (
                    UTC_TIMESTAMP(6), 'Existing', 'kakapay', '15002', '15002', 'merchant', 'secret', 'secret'
                )
                """);
        var before = jdbc.queryForList("SELECT * FROM nv_payment_channel");
        if (upgrade) {
            restoreLegacyChannelCode();
            for (String[] constraint : List.of(
                    new String[]{"nv_payment_channel", "ck_payment_channel_provider"},
                    new String[]{"nv_payment_transaction", "ck_payment_transaction_provider"},
                    new String[]{"nv_payment_provider_bank_code", "ck_payment_provider_bank_code_provider"})) {
                jdbc.execute("ALTER TABLE " + constraint[0] + " DROP CHECK " + constraint[1]
                        + ", ADD CONSTRAINT " + constraint[1]
                        + " CHECK (provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay'))");
            }
            for (String[] constraint : List.of(
                    new String[]{"nv_payment_channel", "ck_payment_channel_provider_configuration"},
                    new String[]{"nv_payment_transaction", "ck_payment_snapshot_provider_configuration"})) {
                jdbc.execute("ALTER TABLE " + constraint[0] + " DROP CHECK " + constraint[1]
                        + ", ADD CONSTRAINT " + constraint[1]
                        + " CHECK (provider IS NULL OR (provider = 'shpay' AND provider_channel_code IS NULL AND app_id IS NOT NULL)"
                        + " OR (provider <> 'shpay' AND provider_channel_code IS NOT NULL AND app_id IS NULL))");
            }
            runScript("sql/schema/upgrade/payment/2026-09-18-add-xingqiupay.sql");
            splitChannelCodes();
        }
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_channel")).isEqualTo(before);
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, app_id, mch_id, collection_secret, transfer_secret
                )
                VALUES (
                    UTC_TIMESTAMP(6), 'XingQiuPay', 'xingqiupay', 'app_test', 'M-test', 'secret', 'secret'
                )
                """);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE provider = 'xingqiupay'", Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (create_time, type, ref_id, operation, transaction_no, status,
                    amount, initiated_at, callback_url, payment_channel_id, channel_title, provider, app_id, mch_id, endpoint, secret)
                VALUES (UTC_TIMESTAMP(6), 'DEPOSIT', 1, 'COLLECTION', 'XQ-SCHEMA', 'IN_PROGRESS', 100,
                    UTC_TIMESTAMP(6), 'https://callback.test', ?, 'XingQiuPay', 'xingqiupay', 'app_test',
                    'M-test', 'https://provider.test/openapi/payin/create', 'secret')
                """, channelId);
        jdbc.update("INSERT INTO nv_payment_bank (create_time, name, symbol, enabled) VALUES (UTC_TIMESTAMP(6), 'Bank', 'BANK', 1)");
        Long bankId = jdbc.queryForObject("SELECT id FROM nv_payment_bank", Long.class);
        jdbc.update("INSERT INTO nv_payment_provider_bank_code (create_time, payment_bank_id, provider, bank_code)"
                + " VALUES (UTC_TIMESTAMP(6), ?, 'xingqiupay', '044')", bankId);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_payment_channel SET collection_channel_code='fixed' WHERE id=?", channelId))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_payment_transaction SET app_id=NULL WHERE transaction_no='XQ-SCHEMA'"))
                .isInstanceOf(RuntimeException.class);
        if (upgrade) {
            var channels = jdbc.queryForList("SELECT * FROM nv_payment_channel ORDER BY id");
            var transactions = jdbc.queryForList("SELECT * FROM nv_payment_transaction");
            restoreLegacyChannelCode();
            runScript("sql/schema/upgrade/payment/2026-09-18-add-xingqiupay.sql");
            splitChannelCodes();
            assertThat(jdbc.queryForList("SELECT * FROM nv_payment_channel ORDER BY id")).isEqualTo(channels);
            assertThat(jdbc.queryForList("SELECT * FROM nv_payment_transaction")).isEqualTo(transactions);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void kakaPayIsAcceptedByFreshAndUpgradedSchemasWithoutLosingExistingRows(boolean upgrade) {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret
                ) VALUES (
                    UTC_TIMESTAMP(6), 'Existing Channel', 'nekpay', '520', '520', 'test-merchant', 'test-secret', 'test-secret'
                )
                """);
        if (upgrade) {
            restorePreKakaPaySchema();
            runScript("sql/schema/upgrade/baselines/2026-09-17-qint-0917-to-kakapay.sql");
        }
        assertThat(jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret
                ) VALUES (
                    UTC_TIMESTAMP(6), 'KakaPay Test', 'kakapay', '15002', '15002', 'test-merchant', 'test-secret', 'test-secret'
                )
                """)).isEqualTo(1);
        Long channelId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE provider = 'kakapay'", Long.class);
        assertThat(jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no, status, amount,
                    initiated_at, callback_url, payment_channel_id, channel_title, provider,
                    provider_channel_code, provider_bank_code, mch_id, endpoint, secret
                ) VALUES (
                    UTC_TIMESTAMP(6), 'WITHDRAWAL', 1, 'TRANSFER', 'KAKA-SCHEMA-1',
                    'IN_PROGRESS', 100, UTC_TIMESTAMP(6), 'https://callback.test', ?,
                    'KakaPay Test', 'kakapay', '15002', '044', 'test-merchant',
                    'https://provider.test', 'test-secret'
                )
                """, channelId)).isEqualTo(1);
        jdbc.update("""
                INSERT INTO nv_payment_bank (create_time, name, symbol, enabled)
                VALUES (UTC_TIMESTAMP(6), 'AccessBank', 'ACCESSBANK', 1)
                """);
        Long bankId = jdbc.queryForObject("SELECT id FROM nv_payment_bank", Long.class);
        assertThat(jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (create_time, payment_bank_id, provider, bank_code)
                VALUES (UTC_TIMESTAMP(6), ?, 'kakapay', '044')
                """, bankId)).isEqualTo(1);
        if (upgrade) {
            assertThatThrownBy(() -> runScript("sql/schema/upgrade/baselines/2026-09-17-qint-0917-to-kakapay.sql"))
                    .hasMessageContaining("qint_0917_upgrade_precondition");
        }
        assertThat(jdbc.queryForList("SELECT title FROM nv_payment_channel ORDER BY id", String.class))
                .containsExactly("Existing Channel", "KakaPay Test");
        assertThat(jdbc.queryForObject("SELECT provider FROM nv_payment_transaction", String.class))
                .isEqualTo("kakapay");
        assertThat(jdbc.queryForObject("SELECT bank_code FROM nv_payment_provider_bank_code", String.class))
                .isEqualTo("044");
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE nv_payment_channel SET provider = 'unknown' WHERE id = ?", channelId))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void depositSchemaSeedsMissingAmountOptionsWithoutProvisioningMerchantSecrets() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");

        assertThat(depositAmounts())
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(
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
                "SELECT COUNT(*) FROM nv_payment_channel", Integer.class)).isZero();

        jdbc.update("DELETE FROM nv_deposit_amount_option WHERE amount = 3000.00");
        jdbc.update("""
                INSERT INTO nv_deposit_amount_option (create_time, amount)
                VALUES (UTC_TIMESTAMP(6), 1234.56)
                """);
        runScript("sql/schema/13_customer_deposit.sql");

        assertThat(depositAmounts())
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(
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
                "SELECT COUNT(*) FROM nv_payment_channel", Integer.class)).isZero();
    }

    @Test
    void referralAndWithdrawalSchemaInitializeTheConfirmedDataFoundation() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        assertThat(jdbc.queryForObject("SELECT value FROM nv_setting WHERE name = 'WITHDRAWAL_DAILY_LIMIT'",
                String.class)).isEqualTo("1");
        jdbc.update("UPDATE nv_setting SET value = '3' WHERE name = 'WITHDRAWAL_DAILY_LIMIT'");
        runScript("sql/schema/15_customer_withdrawal.sql");
        assertThat(jdbc.queryForObject("SELECT value FROM nv_setting WHERE name = 'WITHDRAWAL_DAILY_LIMIT'",
                String.class)).isEqualTo("3");
        runScript("sql/schema/16_payment_banks.sql");

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_referral_tier", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_bank", Integer.class)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_provider_bank_code",
                Integer.class)).isZero();
        assertThat(columnDefinition("nv_payment_bank", "symbol"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "NO")
                .containsEntry("character_maximum_length", 400L)
                .containsEntry("collation_name", "utf8mb4_bin");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.statistics
                 WHERE table_schema = database()
                   AND table_name = 'nv_payment_bank'
                   AND index_name = 'uk_payment_bank_symbol'
                   AND non_unique = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.columns
                 WHERE table_schema = database()
                   AND table_name = 'nv_payment_bank'
                   AND column_name IN ('bank_code', 'channel_tags')
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.statistics
                 WHERE table_schema = database()
                   AND table_name = 'nv_payment_provider_bank_code'
                   AND index_name IN (
                       'uk_payment_provider_bank',
                       'uk_payment_provider_bank_code'
                   )
                   AND non_unique = 0
                """, Integer.class)).isEqualTo(4);
        assertThat(columnDefinition("nv_withdrawal", "termination_reason"))
                .containsEntry("data_type", "varchar")
                .containsEntry("is_nullable", "YES");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.tables
                 WHERE table_schema = database()
                   AND table_name = 'nv_withdrawal_recipient_change_log'
                """, Integer.class)).isEqualTo(1);
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    del, create_time, name, symbol, enabled
                ) VALUES
                    (0, UTC_TIMESTAMP(6), 'Lower', 'abc', 1),
                    (0, UTC_TIMESTAMP(6), 'Upper', 'ABC', 1)
                """);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_payment_bank (
                    del, create_time, name, symbol, enabled
                ) VALUES (0, UTC_TIMESTAMP(6), 'Duplicate', 'abc', 1)
                """))
                .isInstanceOf(RuntimeException.class);
        Long lowerBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = 'abc'",
                Long.class);
        Long upperBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = 'ABC'",
                Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (
                    create_time, payment_bank_id, provider, bank_code
                ) VALUES
                    (UTC_TIMESTAMP(6), ?, 'nekpay', 'NGR044'),
                    (UTC_TIMESTAMP(6), ?, 'suppay', '044')
                """, lowerBankId, lowerBankId);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (
                    create_time, payment_bank_id, provider, bank_code
                ) VALUES (UTC_TIMESTAMP(6), ?, 'nekpay', 'NGR999')
                """, lowerBankId))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (
                    create_time, payment_bank_id, provider, bank_code
                ) VALUES (UTC_TIMESTAMP(6), ?, 'nekpay', 'NGR044')
                """, upperBankId))
                .isInstanceOf(RuntimeException.class);
        assertThat(jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (
                    create_time, payment_bank_id, provider, bank_code
                ) VALUES (UTC_TIMESTAMP(6), ?, 'watchpay', 'NGR044')
                """, upperBankId)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_withdrawal (
                    create_time, customer_id, payment_bank_id,
                    account_holder, account_number, bank_name,
                    amount, fee, net_amount,
                    status, termination_reason
                ) VALUES (
                    UTC_TIMESTAMP(6), 1, ?, 'Holder', '1', 'Bank',
                    100.00, 0.00, 100.00, 'TRANSFER_FAILED', ''
                )
                """, lowerBankId))
                .isInstanceOf(RuntimeException.class);
        jdbc.update("""
                INSERT INTO nv_withdrawal_recipient_change_log (
                    create_time, withdrawal_id, customer_id, admin_id, reason,
                    before_payment_bank_id, before_bank_name,
                    before_account_holder, before_account_number,
                    after_payment_bank_id, after_bank_name,
                    after_account_holder, after_account_number
                ) VALUES (
                    UTC_TIMESTAMP(6), 1, 1, 1, 'Correction',
                    ?, 'Old Bank', 'Old Holder', '1',
                    ?, 'New Bank', 'New Holder', '2'
                )
                """, lowerBankId, upperBankId);
        assertThat(triggerCount("nv_withdrawal_recipient_change_log")).isZero();
        assertThat(jdbc.update("""
                UPDATE nv_withdrawal_recipient_change_log
                   SET reason = 'Changed'
                """)).isEqualTo(1);
        assertThat(jdbc.update("""
                DELETE FROM nv_withdrawal_recipient_change_log
                """)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_withdrawal_amount_option", Integer.class))
                .isEqualTo(10);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.columns
                 WHERE table_schema = database()
                   AND table_name = 'nv_withdrawal_account'
                   AND column_name = 'del'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.statistics
                 WHERE table_schema = database()
                   AND table_name = 'nv_withdrawal_account'
                   AND index_name = 'uk_withdrawal_account_customer'
                   AND non_unique = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_setting
                 WHERE name IN (
                    'WITHDRAWAL_DAILY_LIMIT', 'WITHDRAWAL_FEE_RATE', 'WITHDRAWAL_MIN_AMOUNT',
                    'WITHDRAWAL_MAX_AMOUNT',
                    'WITHDRAWAL_SUBMISSION_WINDOW_ENABLED',
                    'WITHDRAWAL_SUBMISSION_WEEKDAYS',
                    'WITHDRAWAL_SUBMISSION_START_TIME',
                    'WITHDRAWAL_SUBMISSION_END_TIME',
                    'WITHDRAWAL_SUBMISSION_TIME_ZONE',
                    'WORK_SCHEDULE_WEEKDAYS', 'WORK_SCHEDULE_TIME_ZONE'
                 )
                """, Integer.class)).isEqualTo(11);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_setting
                 WHERE name IN (
                    'WITHDRAWAL_PROCESSING_START_TIME',
                    'WITHDRAWAL_PROCESSING_END_TIME'
                 )
                """, Integer.class)).isZero();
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
        runScript("sql/schema/16_payment_banks.sql");
        runScript("sql/schema/17_customer_finance_permissions.sql");
        runScript("sql/schema/17_customer_finance_permissions.sql");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_permission
                 WHERE code IN (
                    'GET:/provider-callback/collection/{transactionNo}',
                    'GET:/provider-callback/transfer/{transactionNo}',
                    'POST:/provider-callback/collection/{transactionNo}',
                    'POST:/provider-callback/transfer/{transactionNo}'
                 )
                   AND public_access = 1 AND del = 0
                """, Integer.class)).isEqualTo(4);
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
                "customer",
                "POST:/withdrawal-account/query"))
                .isEqualTo(1);
        assertThat(rolePermissionCount(
                "customer",
                "POST:/withdrawal-account/bind"))
                .isEqualTo(1);
        assertThat(rolePermissionCount(
                "customer",
                "POST:/payment-bank/enabled/page"))
                .isEqualTo(1);
        assertThat(rolePermissionCount(
                "customer",
                "POST:/payment-bank/enabled"))
                .isZero();
        assertThat(rolePermissionCount(
                "customer",
                "POST:/withdrawal-account/save"))
                .isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE name IN (
                       'Finance', 'Deposit', 'Withdrawal',
                       'PaymentTransaction', 'Ledger')
                   AND del = 0
                """, Integer.class)).isEqualTo(5);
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
                              'menu.system.workSetting.title',
                              'menu.system.referralLevelSetting.title',
                              'menu.system.update',
                              'menu.customer.updateReferralTier',
                              'menu.customer.enableAutomaticTier',
                              'menu.customer.addBalance',
                              'menu.customer.deductBalance',
                              'menu.customer.dailyEarningRate',
                              'menu.customer.withdrawalAccount')
                        GROUP BY message_key
                       HAVING COUNT(DISTINCT locale) <> 4
                  ) incomplete_message
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_menu
                 WHERE access_code IN (
                    'customer:balance:add', 'customer:balance:deduct',
                    'customer:daily-earning-rate:update',
                    'customer:withdrawal-account:manage'
                 )
                   AND del = 0
                """, Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_menu
                 WHERE access_code IN (
                    'finance:payment-bank:import',
                    'finance:withdrawal:transfer-acknowledged',
                    'finance:withdrawal:recipient',
                    'finance:withdrawal:terminate',
                    'finance:payment-transaction:data'
                 ) AND del = 0
                """, Integer.class)).isEqualTo(5);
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
                "GET:/customer/info/{id}",
                "GET:/customer/team-info/{id}"))
                .isEqualTo(4);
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
                "GET:/customer/info/{id}",
                "GET:/customer/team-info/{id}"))
                .isEqualTo(4);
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
                  FROM sys_i18n
                 WHERE message_key LIKE 'menu.system.customer.%'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM sys_i18n
                 WHERE message_key LIKE 'menu.customer.%'
                """, Integer.class)).isEqualTo(20);
    }

    private int operationPermissionCount(String... codes) {
        String placeholders = String.join(",", java.util.Collections.nCopies(
                codes.length, "?"));
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_permission
                 WHERE code IN (%s)
                   AND del = 0
                """.formatted(placeholders), Integer.class, (Object[]) codes);
    }

    private java.util.Map<String, Object> columnDefinition(String table, String column) {
        return jdbc.queryForMap("""
                SELECT data_type, is_nullable,
                       character_maximum_length, collation_name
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

    @Test
    void withdrawalPhoneUpgradeBackfillsOnlyValidCustomerContactsAndPreservesHistory() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        restorePreKakaPaySchema();
        jdbc.update("""
                INSERT INTO nv_payment_bank (id, create_time, name, symbol, enabled)
                VALUES (41, UTC_TIMESTAMP(6), 'Migration Bank', 'MIGRATIONBANK', 1)
                """);
        String[][] contacts = {
                {"234", "8012345678"}, {"234", "0123456789"},
                {"1", "8012345678"}, {"234", "801234567"}, {"234", "08012345678"},
                {"234", "2348012345678"}, {"234", "801234567a"}, {"234", "８012345688"}
        };
        for (int index = 0; index < contacts.length; index++) {
            long id = 41L + index;
            jdbc.update("""
                    INSERT INTO nv_customer (
                        id, del, create_time, user_id, dial_code, phone, password,
                        nickname, status, invitation_code, reg_ip
                    ) VALUES (?, 0, UTC_TIMESTAMP(6), ?, ?, ?, 'hash', 'Migration Customer',
                        1, ?, '127.0.0.1')
                    """, id, id, contacts[index][0], contacts[index][1], "9100" + id);
            jdbc.update("""
                    INSERT INTO nv_withdrawal_account (
                        create_time, customer_id, payment_bank_id, account_holder, account_number
                    ) VALUES (UTC_TIMESTAMP(6), ?, 41, 'Saved Holder', ?)
                    """, id, "ACC" + id);
        }
        jdbc.update("""
                INSERT INTO nv_withdrawal (
                    id, create_time, customer_id, payment_bank_id, account_holder, account_number,
                    bank_name, amount, fee, net_amount, status
                ) VALUES (41, UTC_TIMESTAMP(6), 43, 41, 'Historical Holder', 'HISTORY43',
                    'Migration Bank', 1000, 0, 1000, 'APPROVED')
                """);
        var history = jdbc.queryForMap("SELECT account_holder, account_number, status, amount FROM nv_withdrawal WHERE id = 41");

        runScript("sql/schema/upgrade/baselines/2026-09-17-qint-0917-to-kakapay.sql");

        assertThat(jdbc.queryForList("SELECT customer_id FROM nv_withdrawal_account ORDER BY customer_id", Long.class))
                .containsExactly(41L, 42L);
        assertThat(jdbc.queryForMap("SELECT dial_code, phone FROM nv_withdrawal_account WHERE customer_id = 41"))
                .containsEntry("dial_code", "234").containsEntry("phone", "8012345678");
        assertThat(jdbc.queryForObject("SELECT phone FROM nv_withdrawal_account WHERE customer_id = 42", String.class))
                .isEqualTo("0123456789");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_customer WHERE id BETWEEN 41 AND 48", Integer.class))
                .isEqualTo(8);
        assertThat(jdbc.queryForMap("SELECT account_holder, account_number, status, amount FROM nv_withdrawal WHERE id = 41"))
                .isEqualTo(history);
        assertThat(jdbc.queryForObject("SELECT recipient_phone FROM nv_withdrawal WHERE id = 41", String.class)).isNull();
        assertThat(columnDefinition("nv_withdrawal_account", "phone")).containsEntry("is_nullable", "NO");
    }

    private void restorePreKakaPaySchema() {
        jdbc.execute("ALTER TABLE nv_withdrawal_account DROP COLUMN dial_code, DROP COLUMN phone");
        jdbc.execute("ALTER TABLE nv_withdrawal DROP COLUMN recipient_dial_code, DROP COLUMN recipient_phone");
        jdbc.execute("ALTER TABLE nv_withdrawal_recipient_change_log DROP COLUMN before_dial_code, "
                + "DROP COLUMN before_phone, DROP COLUMN after_dial_code, DROP COLUMN after_phone");
        Map<String, String> checks = Map.of(
                "nv_payment_channel", "ck_payment_channel_provider",
                "nv_payment_transaction", "ck_payment_transaction_provider",
                "nv_payment_provider_bank_code", "ck_payment_provider_bank_code_provider");
        checks.forEach((table, constraint) -> jdbc.execute("ALTER TABLE " + table
                + " DROP CHECK " + constraint + ", ADD CONSTRAINT " + constraint
                + " CHECK (provider IN ('nekpay', 'watchpay', 'suppay', 'shpay'))"));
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

    private int insertPaymentTransaction(
            String type,
            String operation,
            String transactionNo,
            String providerBankCode) {
        return jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no,
                    status, amount, initiated_at, callback_url, channel_title,
                    provider_bank_code
                ) VALUES (
                    UTC_TIMESTAMP(6), ?, 1, ?, ?, 'FAILED', 1.00,
                    UTC_TIMESTAMP(6), 'https://callback.test', 'Historical', ?
                )
                """, type, operation, transactionNo, providerBankCode);
    }

    private int triggerCount(String tableName) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.triggers
                 WHERE trigger_schema = database()
                   AND event_object_table = ?
                """, Integer.class, tableName);
    }

    @Test
    void splitChannelCodesCopiesLegacyValuesPreservesSnapshotsAndAllowsIndependentEdits() {
        runScript("sql/schema/11_customer_finance.sql");
        runScript("sql/schema/13_customer_deposit.sql");
        runScript("sql/schema/14_customer_referral.sql");
        runScript("sql/schema/15_customer_withdrawal.sql");
        restoreLegacyChannelCode();
        for (String provider : List.of("nekpay", "watchpay", "suppay", "kakapay", "dxpay", "shpay", "xingqiupay")) {
            boolean app = provider.equals("shpay") || provider.equals("xingqiupay");
            jdbc.update("""
                    INSERT INTO nv_payment_channel (create_time, update_time, title, provider, provider_channel_code,
                        app_id, mch_id, collection_secret, transfer_secret, enabled, del)
                    VALUES ('2026-09-01 01:02:03', '2026-09-02 01:02:03', ?, ?, ?, ?, 'merchant', 'collection', 'transfer', 0, 1)
                    """, provider, provider, app ? null : "Original-001", app ? "123" : null);
        }
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE provider='dxpay'", Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (create_time, type, ref_id, operation, transaction_no, status,
                    amount, initiated_at, callback_url, payment_channel_id, channel_title, provider, provider_channel_code,
                    mch_id, endpoint, secret)
                VALUES (UTC_TIMESTAMP(6), 'DEPOSIT', 1, 'COLLECTION', 'SPLIT-SNAPSHOT', 'IN_PROGRESS', 100,
                    UTC_TIMESTAMP(6), 'https://callback.test', ?, 'DxPay', 'dxpay', 'Historical-009',
                    'merchant', 'https://provider.test/create', 'snapshot-secret')
                """, channelId);
        var expected = jdbc.queryForList("SELECT * FROM nv_payment_channel ORDER BY id");
        expected.forEach(row -> {
            Object code = row.remove("provider_channel_code");
            row.put("collection_channel_code", code);
            row.put("transfer_channel_code", code);
        });
        var snapshots = jdbc.queryForList("SELECT * FROM nv_payment_transaction");
        splitChannelCodes();
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_channel ORDER BY id")).isEqualTo(expected);
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_transaction")).isEqualTo(snapshots);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()"
                + " AND table_name='nv_payment_channel' AND column_name='provider_channel_code'", Integer.class)).isZero();
        jdbc.update("UPDATE nv_payment_channel SET transfer_channel_code='Transfer-002' WHERE id=?", channelId);
        splitChannelCodes();
        assertThat(jdbc.queryForObject("SELECT collection_channel_code FROM nv_payment_channel WHERE id=?", String.class, channelId))
                .isEqualTo("Original-001");
        assertThat(jdbc.queryForObject("SELECT transfer_channel_code FROM nv_payment_channel WHERE id=?", String.class, channelId))
                .isEqualTo("Transfer-002");
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_transaction")).isEqualTo(snapshots);
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_payment_channel SET transfer_channel_code=NULL WHERE id=?", channelId))
                .isInstanceOf(RuntimeException.class);
    }

    private void restoreLegacyChannelCode() {
        jdbc.execute("""
                ALTER TABLE nv_payment_channel
                  DROP CHECK ck_payment_channel_provider_configuration,
                  DROP INDEX uk_payment_channel_provider_codes,
                  DROP COLUMN transfer_channel_code,
                  CHANGE COLUMN collection_channel_code provider_channel_code varchar(191)
                    CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL,
                  ADD UNIQUE KEY uk_payment_channel_provider_code (provider, provider_channel_code),
                  ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
                    (provider IN ('shpay','xingqiupay') AND provider_channel_code IS NULL AND app_id IS NOT NULL)
                    OR (provider NOT IN ('shpay','xingqiupay') AND provider_channel_code IS NOT NULL AND app_id IS NULL))
                """);
    }

    private void splitChannelCodes() {
        com.gnilc.fission.support.DatabaseSchemaTestSupport.runMysqlScript(jdbc,
                new ClassPathResource("sql/schema/upgrade/payment/2026-09-24-split-payment-channel-codes.sql"));
    }

    private void runScript(String path) {
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
    }

    private void dropSchema() {
        jdbc.execute("""
                DROP TABLE IF EXISTS
                    nv_withdrawal_recipient_change_log, nv_withdrawal,
                    nv_withdrawal_amount_option, nv_withdrawal_account,
                    nv_payment_provider_bank_code, nv_payment_bank,
                    nv_referral_tier,
                    nv_provider_callback_log, nv_payment_sub_transaction,
                    nv_payment_transaction, nv_deposit,
                    nv_deposit_amount_option, nv_payment_channel,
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
