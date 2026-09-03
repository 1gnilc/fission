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
import java.util.Map;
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
            "sql/changeset/260903-ec6156dd/00_admin_capability_roles.sql";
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
                "sql/fixture/admin_capability_role_legacy_baseline.sql"));
        populator.execute(dataSource);
    }

    @Test
    void migrationMapsEveryHolderByLegacyRoleAndPreservesEffectiveAccess() {
        long customerDepositSubject = 900_001L;
        long withdrawalSubject = 900_002L;
        long financeSubject = 900_003L;
        long customEquivalentSubject = 900_004L;
        insertSubject(customerDepositSubject);
        insertSubject(withdrawalSubject);
        insertSubject(financeSubject);
        insertSubject(customEquivalentSubject);
        assignRoles(customerDepositSubject,
                "customer:manager", "deposit:operator", "payment-channel:viewer");
        assignRoles(withdrawalSubject, "withdrawal:manager");
        assignRoles(financeSubject, "finance:manager");
        createCustomPaymentChannelListRole(customEquivalentSubject);
        assignRoles(customEquivalentSubject, "payment-channel:viewer");

        Set<String> customerDepositPermissions = effectivePermissionCodes(customerDepositSubject);
        Set<String> customerDepositMenus = effectiveMenuNames(customerDepositSubject);
        Set<String> withdrawalPermissions = effectivePermissionCodes(withdrawalSubject);
        Set<String> withdrawalMenus = effectiveMenuNames(withdrawalSubject);
        Set<String> financePermissions = effectivePermissionCodes(financeSubject);
        Set<String> financeMenus = effectiveMenuNames(financeSubject);
        Set<String> customPermissions = effectivePermissionCodes(customEquivalentSubject);
        Set<String> customMenus = effectiveMenuNames(customEquivalentSubject);

        runScript(MIGRATION);

        assertThat(effectivePermissionCodes(customerDepositSubject))
                .containsExactlyInAnyOrderElementsOf(withAdditions(
                        customerDepositPermissions, "POST:/payment-bank/list"));
        assertThat(effectiveMenuNames(customerDepositSubject))
                .containsExactlyInAnyOrderElementsOf(customerDepositMenus);
        assertThat(effectivePermissionCodes(withdrawalSubject))
                .containsExactlyInAnyOrderElementsOf(withAdditions(
                        withdrawalPermissions, "POST:/payment-bank/list"));
        assertThat(effectiveMenuNames(withdrawalSubject))
                .containsExactlyInAnyOrderElementsOf(withdrawalMenus);
        assertThat(effectivePermissionCodes(financeSubject))
                .containsExactlyInAnyOrderElementsOf(financePermissions);
        assertThat(effectiveMenuNames(financeSubject))
                .containsExactlyInAnyOrderElementsOf(financeMenus);
        assertThat(effectivePermissionCodes(customEquivalentSubject))
                .containsExactlyInAnyOrderElementsOf(customPermissions);
        assertThat(effectiveMenuNames(customEquivalentSubject))
                .containsExactlyInAnyOrderElementsOf(customMenus);

        assertThat(roleCodes(customerDepositSubject))
                .contains("customer:view", "customer:status:update",
                        "customer:withdrawal-account:manage",
                        "finance:deposit:view", "finance:deposit:complete")
                .doesNotContain("customer:manager", "deposit:operator",
                        "payment-channel:viewer");
        assertThat(roleCodes(withdrawalSubject))
                .contains("finance:withdrawal:view", "finance:withdrawal:approve",
                        "finance:withdrawal:transfer", "finance:withdrawal:recipient")
                .doesNotContain("withdrawal:manager");
        assertThat(roleCodes(customEquivalentSubject))
                .containsExactly("custom:payment-channel-list")
                .doesNotContain("payment-channel:viewer");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_role
                 WHERE del = 0
                   AND built_in = 1
                   AND name LIKE '%员%'
                """, Integer.class)).isZero();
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
                  FROM az_role
                 WHERE code = 'custom:payment-channel-list'
                   AND name = '通道列表自定义查询'
                   AND remark = '保留的 Custom Role'
                   AND built_in = 0
                   AND del = 0
                """, Integer.class)).isEqualTo(1);

        List<String> migratedCatalog = activeBuiltInCatalog(jdbc);
        runScript("sql/schema/21_admin_capability_roles.sql");
        assertThat(activeBuiltInCatalog(jdbc)).containsExactlyElementsOf(migratedCatalog);

        int roleCount = jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class);
        assertThatThrownBy(() -> runScript(MIGRATION))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class))
                .isEqualTo(roleCount);
    }

    @Test
    void migrationRejectsStandalonePaymentChannelViewerBeforePersistentWrites() {
        long subject = 900_005L;
        insertSubject(subject);
        assignRoles(subject, "payment-channel:viewer");

        int roleCount = jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class);

        assertThatThrownBy(() -> runScript(MIGRATION))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM az_role", Integer.class))
                .isEqualTo(roleCount);
        assertThat(roleCodes(subject)).containsExactly("payment-channel:viewer");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM az_role
                 WHERE code = 'customer:view'
                """, Integer.class)).isZero();
    }

    @Test
    void migrationMapsEveryRemainingLegacyRoleAndAllOfItsHolders() {
        Map<String, List<String>> expectedMappings = Map.of(
                "setting:manager", List.of(
                        "setting:reg:view", "setting:reg:update",
                        "setting:payment:view", "setting:payment:update",
                        "setting:withdrawal:view", "setting:withdrawal:update",
                        "setting:referral-level:view", "setting:referral-level:update",
                        "setting:referral-tier:view", "setting:referral-tier:update",
                        "setting:log:view"),
                "business-setting:manager", List.of(
                        "setting:reg:view", "setting:reg:update",
                        "setting:payment:view", "setting:payment:update",
                        "setting:withdrawal:view", "setting:withdrawal:update",
                        "setting:work:view", "setting:work:update",
                        "setting:referral-level:view", "setting:referral-level:update",
                        "setting:customer-support:view", "setting:customer-support:update",
                        "setting:log:view"),
                "support:manager", List.of(
                        "setting:customer-support:view",
                        "setting:customer-support:update"),
                "deposit:manager", List.of(
                        "finance:deposit:view", "finance:deposit:evidence:view",
                        "finance:deposit:complete"),
                "content:manager", List.of(
                        "content:banner:view", "content:banner:create",
                        "content:banner:update", "content:banner:enable",
                        "content:banner:disable", "content:banner:remove",
                        "content:news:view", "content:news:create",
                        "content:news:update", "content:news:enable",
                        "content:news:disable", "content:news:view-count",
                        "content:news:remove", "content:announcement:view",
                        "content:announcement:create", "content:announcement:update",
                        "content:announcement:enable", "content:announcement:disable",
                        "content:announcement:remove", "content:about-us:view",
                        "content:about-us:update"),
                "market:manager", List.of(
                        "market:category:view", "market:category:create",
                        "market:category:update", "market:category:remove",
                        "market:product:view", "market:product:create",
                        "market:product:update", "market:product:remove"));

        long subject = 901_000L;
        Map<String, Long> subjects = new java.util.LinkedHashMap<>();
        for (String legacyRole : expectedMappings.keySet()) {
            insertSubject(subject);
            assignRoles(subject, legacyRole);
            subjects.put(legacyRole, subject);
            subject++;
        }
        long secondSettingHolder = subject++;
        insertSubject(secondSettingHolder);
        assignRoles(secondSettingHolder, "setting:manager");
        long retainedHolder = subject;
        insertSubject(retainedHolder);
        List<String> retainedRoles = List.of(
                "admin", "customer", "rbac:manager", "i18n:manager",
                "image:manager", "statistics:viewer", "customer-ledger:viewer");
        assignRoles(retainedHolder, retainedRoles.toArray(String[]::new));

        runScript(MIGRATION);

        expectedMappings.forEach((legacyRole, capabilityRoles) ->
                assertThat(roleCodes(subjects.get(legacyRole)))
                        .containsExactlyInAnyOrderElementsOf(capabilityRoles)
                        .doesNotContain(legacyRole));
        assertThat(roleCodes(secondSettingHolder))
                .containsExactlyInAnyOrderElementsOf(expectedMappings.get("setting:manager"))
                .doesNotContain("setting:manager");
        assertThat(roleCodes(retainedHolder))
                .containsExactlyInAnyOrderElementsOf(retainedRoles);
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
                   AND routine_name = 'migrate_admin_capability_roles_ec6156dd'
                """, Integer.class)).isZero();
    }

    private void insertSubject(long userId) {
        jdbc.update("""
                INSERT INTO az_user (id, del, create_time, update_time)
                VALUES (?, 0, UTC_TIMESTAMP(6), NULL)
                """, userId);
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
