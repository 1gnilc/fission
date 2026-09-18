package com.gnilc.fission.schema;

import com.gnilc.fission.support.DatabaseSchemaTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证中文 COMMENT 在初始化、存量迁移与初始化重放中的一致性及结构保护。 */
@Testcontainers
@SuppressWarnings("resource")
class DatabaseCommentsMigrationIT {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.0")
            .withDatabaseName("fission_comments_migration_test");

    private static final Pattern COLUMN_COMMENT = Pattern.compile(
            "\\s+COMMENT\\s+'(?:''|\\\\.|[^'\\\\])*'", Pattern.CASE_INSENSITIVE);
    private static final Pattern SQL_STRING_LITERAL = Pattern.compile(
            "(?<![A-Za-z0-9_])(?:_([A-Za-z0-9_]+))?((\\\\?)'(?:''|(?!\\3')(?:\\\\.|[^'\\\\]))*\\3')");

    private JdbcTemplate jdbc;

    @BeforeEach
    void createCurrentDatabase() throws Exception {
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword()));
        MockEnvironment environment = new MockEnvironment().withProperty("app.test.cleanup.enabled", "true");
        environment.setActiveProfiles("test");
        DatabaseSchemaTestSupport.dropAllTables(jdbc, environment);
        initialize();
    }

    @Test
    void freshDatabaseDocumentsEveryPermanentTableAndColumnInChinese() {
        Map<String, String> tableComments = tableComments();
        Map<String, String> columnComments = columnComments();

        assertThat(tableComments).hasSize(41);
        // ever_deposited 由初始化脚本追加，必须包含在最终元数据覆盖范围内。
        assertThat(columnComments).hasSize(395).containsKey("nv_customer.ever_deposited");
        tableComments.forEach(DatabaseCommentsMigrationIT::assertChineseComment);
        columnComments.forEach(DatabaseCommentsMigrationIT::assertChineseComment);
    }

    @Test
    void upgradesLegacyCommentsWithoutChangingSchemaOrDataAndSurvivesReplay() throws Exception {
        insertBusinessEvidence();
        Map<String, String> expectedTables = tableComments();
        Map<String, String> expectedColumns = columnComments();
        var originalSchema = schemaSnapshot();
        var originalData = dataSnapshot();

        replaceWithLegacyComments();
        assertThat(tableComments()).isNotEqualTo(expectedTables);
        assertThat(columnComments()).isNotEqualTo(expectedColumns);
        assertThat(schemaSnapshot()).isEqualTo(originalSchema);
        assertThat(dataSnapshot()).isEqualTo(originalData);

        migrate();
        assertThat(tableComments()).isEqualTo(expectedTables);
        assertThat(columnComments()).isEqualTo(expectedColumns);
        assertThat(schemaSnapshot()).isEqualTo(originalSchema);
        assertThat(dataSnapshot()).isEqualTo(originalData);

        migrate();
        assertThat(tableComments()).isEqualTo(expectedTables);
        assertThat(columnComments()).isEqualTo(expectedColumns);
        assertThat(schemaSnapshot()).isEqualTo(originalSchema);
        assertThat(dataSnapshot()).isEqualTo(originalData);

        // 初始化会更新内置权限等种子数据；这里单独检验后续 MODIFY 不回退注释。
        initialize();
        assertThat(tableComments()).isEqualTo(expectedTables);
        assertThat(columnComments()).isEqualTo(expectedColumns);
    }

    @Test
    void preservesActualI18nCollationsAndCaseSensitiveMessageKeys() {
        Map<String, String> expectedTables = tableComments();
        Map<String, String> expectedColumns = columnComments();
        jdbc.execute("""
                ALTER TABLE sys_i18n
                    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci,
                    MODIFY COLUMN category varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
                    MODIFY COLUMN locale varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
                    MODIFY COLUMN i18n_value text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL
                """);
        jdbc.update("""
                INSERT INTO sys_i18n(category, message_key, locale, i18n_value, create_time)
                VALUES ('default', 'comment.Case', 'zh-CN', '中文与 emoji：🧾', '2026-09-18 00:00:00.123456'),
                       ('default', 'comment.case', 'zh-CN', '不同大小写的独立消息', '2026-09-18 00:00:00.123457')
                """);
        var originalSchema = schemaSnapshot();
        var originalData = dataSnapshot();

        migrate();

        assertThat(tableComments()).isEqualTo(expectedTables);
        assertThat(columnComments()).isEqualTo(expectedColumns);
        assertThat(schemaSnapshot()).isEqualTo(originalSchema);
        assertThat(dataSnapshot()).isEqualTo(originalData);
        assertThat(jdbc.queryForMap("""
                SELECT column_name, collation_name FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_i18n' AND column_name = 'message_key'
                """)).containsEntry("COLLATION_NAME", "utf8mb4_bin");
    }

    @Test
    void historicalStructureMigrationsConvergeToFreshDatabaseComments() {
        jdbc.update("""
                INSERT INTO nv_payment_sub_transaction
                    (create_time, transaction_no, payment_type, outcome, payment_no, amount, provider_amount)
                VALUES ('2026-09-18 01:02:03.123456', 'historical-payment', 'INITIAL', 'SUCCEEDED',
                        'historical-provider-payment', 12.34, 12.340000)
                """);
        Map<String, String> expectedTables = tableComments();
        Map<String, String> expectedColumns = columnComments();
        var expectedSchema = schemaSnapshot();
        var expectedData = dataSnapshot();

        List<String> amountColumns = jdbc.queryForList("""
                SELECT CONCAT(table_name, '.', column_name) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND data_type = 'decimal'
                    AND numeric_precision = 19 AND numeric_scale = 2
                ORDER BY table_name, ordinal_position
                """, String.class);
        assertThat(amountColumns).hasSize(23);
        for (String qualifiedName : amountColumns) {
            String[] names = qualifiedName.split("\\.");
            jdbc.execute("ALTER TABLE " + identifier(names[0]) + " MODIFY COLUMN " + identifier(names[1])
                    + " decimal(23,6) NOT NULL");
        }
        jdbc.execute("""
                ALTER TABLE nv_payment_sub_transaction
                    DROP CHECK ck_payment_sub_transaction_provider_amount,
                    DROP COLUMN provider_amount,
                    DROP CHECK ck_payment_sub_transaction_amount,
                    ADD CONSTRAINT ck_payment_sub_transaction_amount CHECK (amount > 0)
                """);
        jdbc.execute("""
                ALTER TABLE nv_withdrawal_recipient_change_log MODIFY COLUMN reason varchar(500) NOT NULL
                """);
        assertThat(jdbc.queryForObject("SELECT amount FROM nv_payment_sub_transaction", String.class))
                .isEqualTo("12.340000");

        DatabaseSchemaTestSupport.runMysqlScript(jdbc,
                new ClassPathResource("sql/migrations/20260911-money-to-cents.sql"));
        DatabaseSchemaTestSupport.runMysqlScript(jdbc,
                new ClassPathResource("sql/migrations/20260913-withdrawal-operation-evidence.sql"));
        assertThat(columnComments()).isNotEqualTo(expectedColumns);
        assertThat(schemaSnapshot()).isEqualTo(expectedSchema);
        assertThat(dataSnapshot()).isEqualTo(expectedData);

        migrate();

        assertThat(tableComments()).isEqualTo(expectedTables);
        assertThat(columnComments()).isEqualTo(expectedColumns);
        assertThat(schemaSnapshot()).isEqualTo(expectedSchema);
        assertThat(dataSnapshot()).isEqualTo(expectedData);
        assertThat(jdbc.queryForObject("SELECT provider_amount FROM nv_payment_sub_transaction", String.class))
                .isEqualTo("12.340000");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unsupportedStructures")
    void rejectsIncompatibleStructureBeforeChangingAnyComment(String scenario, String change) {
        jdbc.execute("ALTER TABLE az_role COMMENT = 'legacy table comment'");
        jdbc.execute("""
                ALTER TABLE az_role MODIFY COLUMN id bigint NOT NULL AUTO_INCREMENT COMMENT 'legacy field comment'
                """);
        jdbc.execute(change);
        Map<String, String> originalTables = tableComments();
        Map<String, String> originalColumns = columnComments();
        var originalSchema = schemaSnapshot();
        var originalData = dataSnapshot();

        assertThatThrownBy(this::migrate)
                .as(scenario)
                .hasMessageContaining("COMMENT migration blocked");

        assertThat(tableComments()).isEqualTo(originalTables);
        assertThat(columnComments()).isEqualTo(originalColumns);
        assertThat(schemaSnapshot()).isEqualTo(originalSchema);
        assertThat(dataSnapshot()).isEqualTo(originalData);
    }

    private static Stream<Arguments> unsupportedStructures() {
        return Stream.of(
                Arguments.of("旧金额精度", """
                        ALTER TABLE nv_payment_sub_transaction MODIFY COLUMN amount decimal(23,6) NOT NULL
                        """),
                Arguments.of("缺少目标列", "ALTER TABLE sys_i18n DROP COLUMN update_time"),
                Arguments.of("缺少目标表", "DROP TABLE sys_i18n"),
                Arguments.of("默认值不一致", """
                        ALTER TABLE sys_i18n ALTER COLUMN update_time SET DEFAULT '2020-01-02 03:04:05.123456'
                        """),
                Arguments.of("可空性不一致", "ALTER TABLE sys_i18n MODIFY COLUMN create_time datetime(6) NULL"),
                Arguments.of("额外 ON UPDATE 属性", """
                        ALTER TABLE sys_i18n MODIFY COLUMN update_time datetime(6)
                            DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6)
                        """),
                Arguments.of("不可见列", "ALTER TABLE sys_i18n ALTER COLUMN update_time SET INVISIBLE"),
                Arguments.of("生成列", """
                        ALTER TABLE sys_i18n DROP COLUMN update_time,
                            ADD COLUMN update_time datetime(6) GENERATED ALWAYS AS (create_time) STORED
                        """),
                Arguments.of("显式大小写敏感排序规则漂移", """
                        ALTER TABLE sys_i18n MODIFY COLUMN message_key varchar(191)
                            CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL
                        """));
    }

    private void initialize() throws Exception {
        Resource[] scripts = new PathMatchingResourcePatternResolver().getResources("classpath*:sql/schema/*.sql");
        Arrays.sort(scripts, Comparator.comparing(Resource::getFilename));
        assertThat(scripts).hasSize(21);
        for (Resource script : scripts) {
            DatabaseSchemaTestSupport.runMysqlScript(jdbc, script);
        }
    }

    private void migrate() {
        DatabaseSchemaTestSupport.runMysqlScript(jdbc,
                new ClassPathResource("sql/migrations/20260918-chinese-schema-comments.sql"));
    }

    private static void assertChineseComment(String owner, String comment) {
        assertThat(comment).as(owner).isNotBlank();
        assertThat(comment.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN))
                .as("%s 应包含中文说明：%s", owner, comment)
                .isTrue();
    }

    private Map<String, String> tableComments() {
        Map<String, String> result = new LinkedHashMap<>();
        jdbc.query("""
                SELECT table_name, table_comment FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' ORDER BY table_name
                """, (ResultSet row) -> {
            result.put(row.getString(1), row.getString(2));
        });
        return result;
    }

    private Map<String, String> columnComments() {
        Map<String, String> result = new LinkedHashMap<>();
        jdbc.query("""
                SELECT CONCAT(c.table_name, '.', c.column_name), c.column_comment
                FROM information_schema.columns c
                JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name
                WHERE c.table_schema = DATABASE() AND t.table_type = 'BASE TABLE'
                ORDER BY c.table_name, c.ordinal_position
                """, (ResultSet row) -> {
            result.put(row.getString(1), row.getString(2));
        });
        return result;
    }

    private Map<String, List<Map<String, Object>>> schemaSnapshot() {
        // 排除注释及 CARDINALITY、CREATE_TIME 等运行时统计；其余属性用于捕获隐式结构变化。
        return Map.of(
                "tables", jdbc.queryForList("""
                        SELECT table_name, table_type, engine, row_format, auto_increment, table_collation, create_options
                        FROM information_schema.tables
                        WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' ORDER BY table_name
                        """),
                "columns", jdbc.queryForList("""
                        SELECT table_name, column_name, ordinal_position, column_default, is_nullable, data_type,
                               character_maximum_length, character_octet_length, numeric_precision, numeric_scale,
                               datetime_precision, character_set_name, collation_name, column_type, column_key,
                               extra, generation_expression, srs_id
                        FROM information_schema.columns WHERE table_schema = DATABASE()
                        ORDER BY table_name, ordinal_position
                        """),
                "indexes", jdbc.queryForList("""
                        SELECT table_name, non_unique, index_name, seq_in_index, column_name, collation,
                               sub_part, packed, nullable, index_type, comment, index_comment, is_visible, expression
                        FROM information_schema.statistics WHERE table_schema = DATABASE()
                        ORDER BY table_name, index_name, seq_in_index
                        """),
                "constraints", jdbc.queryForList("""
                        SELECT table_name, constraint_name, constraint_type, enforced
                        FROM information_schema.table_constraints WHERE table_schema = DATABASE()
                        ORDER BY table_name, constraint_name
                        """),
                "constraintColumns", jdbc.queryForList("""
                        SELECT table_name, constraint_name, column_name, ordinal_position, position_in_unique_constraint,
                               referenced_table_schema, referenced_table_name, referenced_column_name
                        FROM information_schema.key_column_usage WHERE table_schema = DATABASE()
                        ORDER BY table_name, constraint_name, ordinal_position
                        """),
                "checks", checkSnapshot(),
                "foreignKeys", jdbc.queryForList("""
                        SELECT table_name, constraint_name, unique_constraint_schema, unique_constraint_name,
                               match_option, update_rule, delete_rule, referenced_table_name
                        FROM information_schema.referential_constraints
                        WHERE constraint_schema = DATABASE() ORDER BY table_name, constraint_name
                        """));
    }

    private List<Map<String, Object>> checkSnapshot() {
        List<Map<String, Object>> checks = jdbc.queryForList("""
                SELECT constraint_name, check_clause FROM information_schema.check_constraints
                WHERE constraint_schema = DATABASE() ORDER BY constraint_name
                """);
        for (Map<String, Object> check : checks) {
            check.put("CHECK_CLAUSE", normalizeAsciiLiteralIntroducers((String) check.get("CHECK_CLAUSE")));
        }
        return checks;
    }

    private static String normalizeAsciiLiteralIntroducers(String expression) {
        // MySQL 重述 ASCII 列时会将 CHECK 中纯 ASCII 字面量的 _utf8mb4 引导符改写为 _ascii。
        // CHECK_CLAUSE 可能将引号表示为 \\'；开闭引号使用相同的转义形式，原始表达式保留该表示。
        // 逐个识别完整字符串，避免改写字符串内部的相似文本；非 ASCII 内容、其他字符集及表达式均原样比较。
        Matcher literals = SQL_STRING_LITERAL.matcher(expression);
        return literals.replaceAll(literal -> {
            String charset = literal.group(1);
            String value = literal.group(2);
            boolean equivalentCharset = "utf8mb4".equalsIgnoreCase(charset) || "ascii".equalsIgnoreCase(charset);
            if (equivalentCharset && value.codePoints().allMatch(codePoint -> codePoint <= 0x7f)) {
                return Matcher.quoteReplacement("_ascii" + value);
            }
            return Matcher.quoteReplacement(literal.group());
        });
    }

    private Map<String, List<List<String>>> dataSnapshot() {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        for (String table : tableComments().keySet()) {
            List<String> columns = jdbc.queryForList("""
                    SELECT column_name FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = ? ORDER BY ordinal_position
                    """, String.class, table);
            List<String> primaryKey = jdbc.queryForList("""
                    SELECT column_name FROM information_schema.statistics
                    WHERE table_schema = DATABASE() AND table_name = ? AND index_name = 'PRIMARY' ORDER BY seq_in_index
                    """, String.class, table);
            assertThat(primaryKey).as("%s 的数据快照排序键", table).isNotEmpty();
            String query = "SELECT " + identifiers(columns) + " FROM " + identifier(table)
                    + " ORDER BY " + identifiers(primaryKey);
            result.put(table, jdbc.query(query, (ResultSet rows) -> {
                List<List<String>> values = new ArrayList<>();
                while (rows.next()) {
                    List<String> row = new ArrayList<>();
                    for (int i = 1; i <= columns.size(); i++) {
                        row.add(rows.getString(i));
                    }
                    values.add(row);
                }
                return values;
            }));
        }
        return result;
    }

    private void replaceWithLegacyComments() {
        for (String table : tableComments().keySet()) {
            String createSql = jdbc.queryForObject("SHOW CREATE TABLE " + identifier(table),
                    (row, rowNumber) -> row.getString(2));
            assertThat(createSql).isNotNull();
            List<String> alterations = new ArrayList<>();
            alterations.add("COMMENT = 'legacy table comment'");
            for (String line : createSql.lines().toList()) {
                String definition = line.trim();
                if (!definition.startsWith("`")) {
                    continue;
                }
                if (definition.endsWith(",")) {
                    definition = definition.substring(0, definition.length() - 1);
                }
                String legacyComment = alterations.size() % 2 == 0 ? "" : "legacy field comment";
                alterations.add("MODIFY COLUMN " + COLUMN_COMMENT.matcher(definition).replaceAll("")
                        + " COMMENT '" + legacyComment + "'");
            }
            // 使用数据库实际定义构造旧注释场景，避免测试夹具预先改变默认值或排序规则。
            jdbc.execute("ALTER TABLE " + identifier(table) + " " + String.join(", ", alterations));
        }
    }

    private void insertBusinessEvidence() {
        jdbc.update("""
                INSERT INTO nv_payment_sub_transaction
                    (create_time, transaction_no, payment_type, outcome, payment_no, amount, provider_amount)
                VALUES ('2026-09-18 01:02:03.123456', 'comment-initial', 'INITIAL', 'SUCCEEDED', '付款-🧾', 12.34, 12.345678),
                       ('2026-09-18 01:02:03.123457', 'comment-repeat', 'REPEAT', 'SUCCEEDED', NULL, 0.00, 0.004900)
                """);
        jdbc.update("""
                INSERT INTO nv_setting_log(create_time, name, old_value, new_value, admin_id)
                VALUES ('2026-09-18 01:02:03.123456', 'COMMENT_TEST', NULL, '含中文和单引号''的数据', 17),
                       ('2026-09-18 01:02:03.123457', 'COMMENT_TEST', '', NULL, 18)
                """);
        Long customerId = jdbc.queryForObject("""
                SELECT id FROM nv_customer WHERE dial_code = '234' AND phone = '80666888'
                """, Long.class);
        assertThat(customerId).isNotNull();
        jdbc.update("""
                INSERT INTO nv_product_category(create_time, name, code)
                VALUES ('2026-09-17 01:00:00.123456', '注释迁移分类', 'CommentMigration')
                """);
        Long categoryId = jdbc.queryForObject(
                "SELECT id FROM nv_product_category WHERE code = 'CommentMigration'", Long.class);
        jdbc.update("""
                INSERT INTO nv_product
                    (create_time, category_id, name, image, period_days, amount, daily_earning_rate, level, status)
                VALUES ('2026-09-17 01:01:00.123456', ?, '注释迁移产品', 'market/comment-migration.png',
                        30, 1234.56, 1.00, 1, 'ENABLED')
                """, categoryId);
        Long productId = jdbc.queryForObject(
                "SELECT id FROM nv_product WHERE name = '注释迁移产品'", Long.class);
        jdbc.update("""
                INSERT INTO nv_customer_product_order
                    (create_time, order_no, customer_id, product_id, start_time, end_time, completed_days,
                     amount, earned_amount, earning_balance, last_earning, last_earning_date)
                VALUES ('2026-09-17 01:02:03.123456', 'COMMENT-MIGRATION-ORDER', ?, ?,
                        '2026-09-17 01:02:03.123456', '2026-10-17 00:00:00.000000', 1,
                        1234.56, 12.35, 7.35, 12.35, '2026-09-18')
                """, customerId, productId);
        Long orderId = jdbc.queryForObject(
                "SELECT id FROM nv_customer_product_order WHERE order_no = 'COMMENT-MIGRATION-ORDER'", Long.class);
        // 产品流水的 COMMENT 变更可能重建表，覆盖有值和 NULL 工作日期，避免仅验证空表复制。
        jdbc.update("""
                INSERT INTO nv_customer_product_ledger
                    (create_time, order_id, order_no, customer_id, product_id, level, type, amount, work_date)
                VALUES ('2026-09-17 01:02:03.123456', ?, 'COMMENT-MIGRATION-ORDER', ?, ?, 1, 2, 1234.56, NULL),
                       ('2026-09-18 01:02:03.123456', ?, 'COMMENT-MIGRATION-ORDER', ?, ?, 1, 1, 12.35, '2026-09-18'),
                       ('2026-09-18 01:03:04.654321', ?, 'COMMENT-MIGRATION-ORDER', ?, ?, 1, 3, 5.00, NULL)
                """, orderId, customerId, productId, orderId, customerId, productId, orderId, customerId, productId);
    }

    private static String identifiers(List<String> names) {
        return String.join(", ", names.stream().map(DatabaseCommentsMigrationIT::identifier).toList());
    }

    private static String identifier(String name) {
        return "`" + name.replace("`", "``") + "`";
    }
}
