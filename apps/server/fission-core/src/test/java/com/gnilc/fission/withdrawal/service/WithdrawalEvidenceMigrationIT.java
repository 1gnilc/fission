package com.gnilc.fission.withdrawal.service;

import com.gnilc.fission.support.DatabaseSchemaTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SuppressWarnings("resource")
class WithdrawalEvidenceMigrationIT {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.0")
            .withDatabaseName("withdrawal_evidence_migration_test");

    @Test
    void migrationPreservesExistingReasonsAndCanBeRepeated() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword()));
        jdbc.execute("CREATE TABLE nv_withdrawal_recipient_change_log (id bigint PRIMARY KEY, reason varchar(500) NOT NULL)");
        jdbc.update("INSERT INTO nv_withdrawal_recipient_change_log VALUES (1, 'Existing evidence')");
        var migration = new ClassPathResource("sql/migrations/20260913-withdrawal-operation-evidence.sql");
        DatabaseSchemaTestSupport.runMysqlScript(jdbc, migration);
        DatabaseSchemaTestSupport.runMysqlScript(jdbc, migration);

        assertThat(jdbc.queryForObject("SELECT reason FROM nv_withdrawal_recipient_change_log WHERE id = 1", String.class))
                .isEqualTo("Existing evidence");
        jdbc.update("INSERT INTO nv_withdrawal_recipient_change_log VALUES (2, NULL)");
        assertThat(jdbc.queryForObject("SELECT reason FROM nv_withdrawal_recipient_change_log WHERE id = 2", String.class)).isNull();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                 WHERE table_schema = DATABASE() AND table_name = 'nv_withdrawal_transfer_acknowledgement'
                """, Long.class)).isZero();
    }

    @Test
    void removesTheUnneededAcknowledgementTableFromExistingDeployments() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword()));
        jdbc.execute("CREATE TABLE nv_withdrawal_transfer_acknowledgement (transaction_no varchar(64) PRIMARY KEY)");
        var migration = new ClassPathResource("sql/migrations/20260913-remove-transfer-acknowledgement.sql");
        DatabaseSchemaTestSupport.runMysqlScript(jdbc, migration);
        DatabaseSchemaTestSupport.runMysqlScript(jdbc, migration);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                 WHERE table_schema = DATABASE() AND table_name = 'nv_withdrawal_transfer_acknowledgement'
                """, Long.class)).isZero();
    }
}
