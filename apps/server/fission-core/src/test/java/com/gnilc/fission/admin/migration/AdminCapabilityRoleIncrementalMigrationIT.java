package com.gnilc.fission.admin.migration;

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
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.gnilc.fission.admin.support.AdminRoleCatalogTestSupport.activeBuiltInCatalog;
import static com.gnilc.fission.support.DatabaseSchemaTestSupport.dropAllTables;
import static com.gnilc.fission.support.DatabaseSchemaTestSupport.runMysqlScript;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@TestPropertySource(properties = "app.test.cleanup.enabled=true")
@Testcontainers
@SuppressWarnings("resource")
class AdminCapabilityRoleIncrementalMigrationIT {
    private static final String MIGRATION =
            "sql/changeset/260904-production/00_admin_capability_roles.sql";
    private static final String ISSUE_59_MIGRATION =
            "sql/changeset/260904-production/01_ever_deposited_statistics.sql";
    private static final List<String> BASELINE_SCRIPTS = List.of(
            "01_rbac.sql", "02_admin.sql", "03_framework_permissions.sql",
            "04_rbac_permissions.sql", "05_admin_permissions.sql", "06_i18n.sql",
            "07_rbac_admin.sql", "08_customer.sql", "09_customer_permissions.sql",
            "10_image.sql", "11_customer_finance.sql", "12_customer_operations.sql",
            "13_customer_deposit.sql", "14_customer_referral.sql",
            "15_customer_withdrawal.sql", "16_payment_banks.sql",
            "17_customer_finance_permissions.sql", "18_content.sql", "19_market.sql",
            "20_admin_operations.sql");

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse(
            System.getProperty("app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_admin_capability_role_migration_test")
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
    void loadDeclaredBaseline() {
        dropAllTables(jdbc, environment);
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        BASELINE_SCRIPTS.stream()
                .map(name -> new ClassPathResource("sql/schema/" + name))
                .forEach(populator::addScript);
        populator.addScript(new ClassPathResource(
                "sql/fixture/admin_capability_role_production_baseline.sql"));
        populator.execute(dataSource);
    }

    @Test
    void migrationProjectsProductionRoleSignaturesWithoutUsernameBranches() {
        long firstSubject = 900_001L;
        long secondSubject = 900_002L;
        long thirdSubject = 900_003L;
        long fourthSubject = 900_004L;
        insertSubject(firstSubject);
        insertSubject(secondSubject);
        insertSubject(thirdSubject);
        insertSubject(fourthSubject);
        assignRoles(firstSubject,
                "admin",
                "business-setting:manager",
                "content:manager",
                "customer-ledger:viewer",
                "customer:manager",
                "deposit:operator",
                "market:manager",
                "payment-channel:viewer",
                "statistics:viewer",
                "withdrawal:manager");
        assignRoles(secondSubject,
                "admin",
                "business-setting:manager",
                "content:manager",
                "customer:manager",
                "deposit:manager",
                "finance:manager",
                "i18n:manager",
                "image:manager",
                "market:manager",
                "rbac:manager",
                "setting:manager",
                "statistics:viewer",
                "support:manager",
                "withdrawal:manager");
        assignRoles(thirdSubject,
                "admin",
                "business-setting:manager",
                "content:manager",
                "customer:manager",
                "finance:manager",
                "market:manager",
                "statistics:viewer");
        assignRoles(fourthSubject,
                "admin",
                "customer:manager",
                "deposit:manager",
                "statistics:viewer",
                "withdrawal:manager");

        Set<String> firstPermissions = effectivePermissionCodes(firstSubject);
        Set<String> firstMenus = effectiveMenuNames(firstSubject);
        Set<String> secondPermissions = effectivePermissionCodes(secondSubject);
        Set<String> secondMenus = effectiveMenuNames(secondSubject);
        Set<String> thirdPermissions = effectivePermissionCodes(thirdSubject);
        Set<String> thirdMenus = effectiveMenuNames(thirdSubject);
        Set<String> fourthPermissions = effectivePermissionCodes(fourthSubject);
        Set<String> fourthMenus = effectiveMenuNames(fourthSubject);
        assertThat(firstPermissions).hasSize(93);
        assertThat(firstMenus).hasSize(76);
        assertThat(secondPermissions).hasSize(146);
        assertThat(secondMenus).hasSize(118);
        assertThat(thirdPermissions).hasSize(111);
        assertThat(thirdMenus).hasSize(92);
        assertThat(fourthPermissions).hasSize(48);
        assertThat(fourthMenus).hasSize(29);

        runScript(MIGRATION);

        assertThat(effectivePermissionCodes(firstSubject))
                .hasSize(94)
                .containsExactlyInAnyOrderElementsOf(withAdditions(
                        firstPermissions, "POST:/payment-bank/list"));
        assertThat(effectiveMenuNames(firstSubject))
                .containsExactlyInAnyOrderElementsOf(firstMenus);
        assertThat(effectivePermissionCodes(secondSubject))
                .containsExactlyInAnyOrderElementsOf(secondPermissions);
        assertThat(effectiveMenuNames(secondSubject))
                .containsExactlyInAnyOrderElementsOf(secondMenus);
        assertThat(effectivePermissionCodes(thirdSubject))
                .containsExactlyInAnyOrderElementsOf(thirdPermissions);
        assertThat(effectiveMenuNames(thirdSubject))
                .containsExactlyInAnyOrderElementsOf(thirdMenus);
        assertThat(effectivePermissionCodes(fourthSubject))
                .hasSize(49)
                .containsExactlyInAnyOrderElementsOf(withAdditions(
                        fourthPermissions, "POST:/payment-bank/list"));
        assertThat(effectiveMenuNames(fourthSubject))
                .containsExactlyInAnyOrderElementsOf(fourthMenus);

        assertThat(roleCodes(firstSubject)).containsExactly(
                "admin",
                "content:about-us:manage",
                "content:announcement:manage",
                "content:banner:manage",
                "content:news:manage",
                "customer-ledger:viewer",
                "customer:account:manage",
                "customer:balance-and-earning:manage",
                "customer:referral:manage",
                "customer:withdrawal-account:manage",
                "finance:deposit:process",
                "finance:withdrawal:execute",
                "finance:withdrawal:review",
                "market:category:manage",
                "market:product:manage",
                "setting:customer-operations:manage",
                "setting:log:view",
                "setting:payment-withdrawal:manage",
                "setting:referral-level:manage",
                "statistics:viewer");
        assertThat(roleCodes(secondSubject)).containsExactly(
                "admin",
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
                "finance:payment-bank:manage",
                "finance:payment-channel:manage",
                "finance:payment-transaction-diagnostics:view",
                "finance:withdrawal-amount:manage",
                "finance:withdrawal:execute",
                "finance:withdrawal:review",
                "i18n:manager",
                "image:manager",
                "market:category:manage",
                "market:product:manage",
                "rbac:manager",
                "setting:customer-operations:manage",
                "setting:log:view",
                "setting:payment-withdrawal:manage",
                "setting:referral-rules:manage",
                "statistics:viewer");
        assertThat(roleCodes(thirdSubject)).containsExactly(
                "admin",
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
                "finance:payment-bank:manage",
                "finance:payment-channel:manage",
                "finance:payment-transaction-diagnostics:view",
                "finance:withdrawal-amount:manage",
                "finance:withdrawal:execute",
                "finance:withdrawal:review",
                "market:category:manage",
                "market:product:manage",
                "setting:customer-operations:manage",
                "setting:log:view",
                "setting:payment-withdrawal:manage",
                "setting:referral-level:manage",
                "statistics:viewer");
        assertThat(roleCodes(fourthSubject)).containsExactly(
                "admin",
                "customer:account:manage",
                "customer:balance-and-earning:manage",
                "customer:referral:manage",
                "customer:withdrawal-account:manage",
                "finance:deposit:process",
                "finance:withdrawal:execute",
                "finance:withdrawal:review",
                "statistics:viewer");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role
                 WHERE del = 0
                """, Integer.class)).isEqualTo(31);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role
                 WHERE del = 0 AND built_in = 1
                """, Integer.class)).isEqualTo(30);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE binding.del = 0
                   AND role.del = 0
                   AND role.built_in = 1
                """, Integer.class)).isEqualTo(203);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role_menu binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE binding.del = 0
                   AND role.del = 0
                   AND role.built_in = 1
                """, Integer.class)).isEqualTo(153);
        assertMigrationReferralLevelRole();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(DISTINCT binding.user_id)
                  FROM az_user_role binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE binding.del = 0
                   AND role.del = 0
                   AND role.code = 'setting:referral-level:manage'
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE del = 0
                   AND code IN (
                       'setting:manager', 'business-setting:manager',
                       'support:manager', 'customer:manager', 'finance:manager',
                       'deposit:manager', 'deposit:operator', 'withdrawal:manager',
                       'content:manager', 'market:manager', 'payment-channel:viewer')
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM (
                       SELECT permission_binding.id
                         FROM az_role_permission permission_binding
                         JOIN az_role role ON role.id = permission_binding.role_id
                         JOIN az_permission permission
                           ON permission.id = permission_binding.permission_id
                        WHERE permission_binding.del = 0
                          AND (role.del <> 0 OR permission.del <> 0)
                       UNION ALL
                       SELECT menu_binding.id
                         FROM az_role_menu menu_binding
                         JOIN az_role role ON role.id = menu_binding.role_id
                         JOIN az_menu menu ON menu.id = menu_binding.menu_id
                        WHERE menu_binding.del = 0
                          AND (role.del <> 0 OR menu.del <> 0)
                  ) inactive_target_binding
                """, Integer.class)).isZero();

        runScript(ISSUE_59_MIGRATION);
        List<String> migratedCatalog = activeBuiltInCatalog(jdbc);
        runScript("sql/schema/21_admin_capability_roles.sql");
        assertThat(activeBuiltInCatalog(jdbc)).containsExactlyElementsOf(migratedCatalog);
        assertMigrationReferralLevelRole();

        int roleCount = jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class);
        assertThatThrownBy(() -> runScript(MIGRATION))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class))
                .isEqualTo(roleCount);
    }

    @Test
    void issue59MigrationReconcilesEverDepositedCustomersAndTeamInfoPermission() {
        runScript(MIGRATION);
        insertMigrationCustomer(990_101L, 991_101L, "8019900101", "990101", false, 7L,
                "PLATINUM", false);
        insertMigrationCustomer(990_102L, 991_102L, "8019900102", "990102", false, 0L,
                "REGULAR", false);
        insertMigrationCustomer(990_103L, 991_103L, "8019900103", "990103", true, 0L,
                "REGULAR", false);
        insertMigrationCustomer(990_104L, 991_104L, "8019900104", "990104", false, 0L,
                "REGULAR", true);
        jdbc.update("""
                INSERT INTO nv_team_customer (
                    create_time, customer_id, team_customer_id, level, qualified
                ) VALUES (UTC_TIMESTAMP(6), 990101, 990102, 1, 1)
                """);
        jdbc.update("""
                INSERT INTO nv_customer_ledger (
                    create_time, customer_id, amount, direction, type, ref,
                    balance_before, balance_after
                ) VALUES (
                    UTC_TIMESTAMP(6), 990101, 8.50, 'INCOME',
                    'REFERRAL_LEVEL_REWARD', '990001', 0.00, 8.50
                )
                """);
        insertSuccessfulCollectionEvidence(990_101L, 990_001L, "ISSUE59-A");
        insertSuccessfulCollectionEvidence(990_104L, 990_004L, "ISSUE59-D");

        runScript(ISSUE_59_MIGRATION);
        runScript(ISSUE_59_MIGRATION);

        assertThat(jdbc.queryForObject(
                "SELECT ever_deposited FROM nv_customer WHERE id = 990101",
                Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT ever_deposited FROM nv_customer WHERE id = 990102",
                Boolean.class)).isFalse();
        assertThat(jdbc.queryForObject(
                "SELECT ever_deposited FROM nv_customer WHERE id = 990103",
                Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT ever_deposited FROM nv_customer WHERE id = 990104",
                Boolean.class)).isFalse();
        assertThat(jdbc.queryForMap("""
                SELECT qualified_count, referral_tier
                  FROM nv_customer
                 WHERE id = 990101
                """))
                .containsEntry("qualified_count", 7L)
                .containsEntry("referral_tier", "PLATINUM");
        assertThat(jdbc.queryForObject("""
                SELECT qualified
                  FROM nv_team_customer
                 WHERE customer_id = 990101 AND team_customer_id = 990102
                """, Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("""
                SELECT amount
                  FROM nv_customer_ledger
                 WHERE customer_id = 990101
                """, java.math.BigDecimal.class)).isEqualByComparingTo("8.50");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id
                  JOIN az_permission permission ON permission.id = binding.permission_id
                 WHERE binding.del = 0
                   AND role.del = 0
                   AND permission.del = 0
                   AND permission.code = 'GET:/customer/team-info/{id}'
                   AND role.code IN (
                       'customer:account:manage',
                       'customer:balance-and-earning:manage',
                       'customer:referral:manage',
                       'customer:withdrawal-account:manage'
                   )
                """, Integer.class)).isEqualTo(4);
        assertThat(rolePermissionCodes("statistics:viewer"))
                .doesNotContain("GET:/customer/team-info/{id}");
        assertThat(jdbc.queryForObject("""
                SELECT column_comment
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'ever_deposited'
                """, String.class)).isEqualTo(
                        "是否为已充值客户（已应用至少一笔成功 Collection Payment Sub-Transaction）");
    }

    @Test
    void migrationPreservesOrdinaryCustomRoleAndRetiresRedundantViewer() {
        long subject = 900_005L;
        insertSubject(subject);
        createCustomPaymentChannelListRole(subject);
        assignRoles(subject, "payment-channel:viewer");
        Set<String> permissions = effectivePermissionCodes(subject);
        Set<String> menus = effectiveMenuNames(subject);

        runScript(MIGRATION);

        assertThat(roleCodes(subject))
                .containsExactly("custom:payment-channel-list")
                .doesNotContain("payment-channel:viewer");
        assertThat(effectivePermissionCodes(subject))
                .containsExactlyInAnyOrderElementsOf(permissions);
        assertThat(effectiveMenuNames(subject))
                .containsExactlyInAnyOrderElementsOf(menus);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE code = 'custom:payment-channel-list'
                   AND name = '通道列表自定义查询'
                   AND remark = '保留的 Custom Role'
                   AND built_in = 0
                   AND del = 0
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void migrationRejectsUnrepresentableLegacyCombinationsBeforePersistentWrites() {
        long settingSubject = 900_006L;
        long supportSubject = 900_007L;
        long depositSubject = 900_008L;
        long viewerSubject = 900_009L;
        insertSubject(settingSubject);
        insertSubject(supportSubject);
        insertSubject(depositSubject);
        insertSubject(viewerSubject);
        assignRoles(settingSubject, "setting:manager");
        assignRoles(supportSubject, "support:manager");
        assignRoles(depositSubject, "deposit:operator");
        assignRoles(viewerSubject, "payment-channel:viewer");
        int roleCount = jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class);

        assertThatThrownBy(() -> runScript(MIGRATION))
                .isInstanceOf(DataAccessException.class);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class))
                .isEqualTo(roleCount);
        assertThat(roleCodes(settingSubject)).containsExactly("setting:manager");
        assertThat(roleCodes(supportSubject)).containsExactly("support:manager");
        assertThat(roleCodes(depositSubject)).containsExactly("deposit:operator");
        assertThat(roleCodes(viewerSubject)).containsExactly("payment-channel:viewer");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role
                 WHERE code = 'customer:account:manage'
                """, Integer.class)).isZero();
    }

    @Test
    void transactionFailureRollsBackEveryPersistentRoleChange() {
        long subject = 902_000L;
        insertSubject(subject);
        assignRoles(subject, "customer:manager");
        int roleCount = jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class);
        jdbc.execute("""
                CREATE TRIGGER reject_capability_role_permission_insert
                BEFORE INSERT ON az_role_permission
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'test role permission insert failure'
                """);

        assertThatThrownBy(() -> runScript(MIGRATION))
                .isInstanceOf(DataAccessException.class);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class))
                .isEqualTo(roleCount);
        assertThat(roleCodes(subject)).containsExactly("customer:manager");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.routines
                 WHERE routine_schema = DATABASE()
                   AND routine_name = 'migrate_admin_capability_roles_20260904'
                """, Integer.class)).isZero();
    }

    private void assertMigrationReferralLevelRole() {
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE code = 'setting:referral-level:manage'
                   AND name = '推荐层级设置管理'
                   AND remark = '推荐层级设置管理能力'
                   AND built_in = 0
                   AND del = 0
                """, Integer.class)).isEqualTo(1);
        assertThat(rolePermissionCodes("setting:referral-level:manage"))
                .containsExactly(
                        "POST:/setting/referral-level",
                        "POST:/setting/referral-level/update");
        assertThat(roleMenuNames("setting:referral-level:manage"))
                .containsExactly(
                        "ReferralLevelSetting",
                        "ReferralLevelSettingUpdate",
                        "System");
    }

    private void insertSubject(long userId) {
        jdbc.update("""
                INSERT INTO az_user (id, del, create_time, update_time)
                VALUES (?, 0, UTC_TIMESTAMP(6), NULL)
                """, userId);
    }

    private void insertMigrationCustomer(
            long customerId,
            long userId,
            String phone,
            String invitationCode,
            boolean everDeposited,
            long qualifiedCount,
            String referralTier,
            boolean deleted) {
        jdbc.update("""
                INSERT INTO nv_customer (
                    id, del, create_time, user_id, dial_code, phone, password,
                    nickname, status, qualified_count, ever_deposited,
                    referral_tier, invitation_code, reg_ip
                ) VALUES (
                    ?, ?, UTC_TIMESTAMP(6), ?, '234', ?, 'hash', ?, 1, ?, ?, ?, ?,
                    '127.0.0.1'
                )
                """, customerId, deleted, userId, phone, phone, qualifiedCount,
                everDeposited, referralTier, invitationCode);
    }

    private void insertSuccessfulCollectionEvidence(
            long customerId,
            long depositId,
            String transactionNo) {
        jdbc.update("""
                INSERT INTO nv_deposit (
                    id, create_time, customer_id, principal, gift, paid_amount,
                    status, paid_time
                ) VALUES (
                    ?, UTC_TIMESTAMP(6), ?, 10.00, 0.00, 10.00,
                    'PAID', UTC_TIMESTAMP(6)
                )
                """, depositId, customerId);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no,
                    status, amount, initiated_at, callback_url, channel_title,
                    completion_source, completion_time
                ) VALUES (
                    UTC_TIMESTAMP(6), 'DEPOSIT', ?, 'COLLECTION', ?,
                    'COMPLETED', 10.00, UTC_TIMESTAMP(6),
                    'https://example.test/callback', 'Migration',
                    'PROVIDER', UTC_TIMESTAMP(6)
                )
                """, depositId, transactionNo);
        jdbc.update("""
                INSERT INTO nv_payment_sub_transaction (
                    create_time, transaction_no, payment_type, outcome,
                    payment_no, amount
                ) VALUES (
                    UTC_TIMESTAMP(6), ?, 'INITIAL', 'SUCCEEDED', ?, 10.00
                )
                """, transactionNo, transactionNo + "-PAYMENT");
    }

    private void assignRoles(long userId, String... roleCodes) {
        for (String roleCode : roleCodes) {
            jdbc.update("""
                    INSERT INTO az_user_role (
                        del, create_time, update_time, user_id, role_id
                    )
                    SELECT 0, UTC_TIMESTAMP(6), NULL, ?, role.id
                      FROM az_role role
                     WHERE role.code = ?
                       AND role.del = 0
                    """, userId, roleCode);
        }
    }

    private void createCustomPaymentChannelListRole(long userId) {
        jdbc.update("""
                INSERT INTO az_role (
                    del, create_time, update_time, code, name, remark, built_in
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL, 'custom:payment-channel-list',
                    '通道列表自定义查询', '保留的 Custom Role', 0
                )
                """);
        jdbc.update("""
                INSERT INTO az_role_permission (
                    del, create_time, update_time, role_id, permission_id
                )
                SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
                  FROM az_role role
                  JOIN az_permission permission
                    ON permission.code = 'POST:/payment-channel/list'
                 WHERE role.code = 'custom:payment-channel-list'
                """);
        assignRoles(userId, "custom:payment-channel-list");
    }

    private Set<String> effectivePermissionCodes(long userId) {
        return new LinkedHashSet<>(jdbc.queryForList("""
                SELECT DISTINCT permission.code
                  FROM az_user_role user_binding
                  JOIN az_role role
                    ON role.id = user_binding.role_id
                   AND role.del = 0
                  JOIN az_role_permission role_binding
                    ON role_binding.role_id = role.id
                   AND role_binding.del = 0
                  JOIN az_permission permission
                    ON permission.id = role_binding.permission_id
                   AND permission.del = 0
                 WHERE user_binding.user_id = ?
                   AND user_binding.del = 0
                 ORDER BY permission.code
                """, String.class, userId));
    }

    private List<String> rolePermissionCodes(String roleCode) {
        return jdbc.queryForList("""
                SELECT permission.code
                  FROM az_role_permission binding
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.del = 0
                  JOIN az_permission permission
                    ON permission.id = binding.permission_id
                   AND permission.del = 0
                 WHERE binding.del = 0
                   AND role.code = ?
                 ORDER BY permission.code
                """, String.class, roleCode);
    }

    private Set<String> effectiveMenuNames(long userId) {
        return new LinkedHashSet<>(jdbc.queryForList("""
                SELECT DISTINCT menu.name
                  FROM az_user_role user_binding
                  JOIN az_role role
                    ON role.id = user_binding.role_id
                   AND role.del = 0
                  JOIN az_role_menu role_binding
                    ON role_binding.role_id = role.id
                   AND role_binding.del = 0
                  JOIN az_menu menu
                    ON menu.id = role_binding.menu_id
                   AND menu.del = 0
                 WHERE user_binding.user_id = ?
                   AND user_binding.del = 0
                 ORDER BY menu.name
                """, String.class, userId));
    }

    private List<String> roleMenuNames(String roleCode) {
        return jdbc.queryForList("""
                SELECT menu.name
                  FROM az_role_menu binding
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.del = 0
                  JOIN az_menu menu
                    ON menu.id = binding.menu_id
                   AND menu.del = 0
                 WHERE binding.del = 0
                   AND role.code = ?
                 ORDER BY menu.name
                """, String.class, roleCode);
    }

    private List<String> roleCodes(long userId) {
        return jdbc.queryForList("""
                SELECT role.code
                  FROM az_user_role binding
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.del = 0
                 WHERE binding.user_id = ?
                   AND binding.del = 0
                 ORDER BY role.code
                """, String.class, userId);
    }

    private Set<String> withAdditions(Set<String> current, String... additions) {
        Set<String> expected = new LinkedHashSet<>(current);
        expected.addAll(List.of(additions));
        return expected;
    }

    private void runScript(String path) {
        if (MIGRATION.equals(path)) {
            runMysqlScript(jdbc, new ClassPathResource(path));
            return;
        }
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
    }
}
