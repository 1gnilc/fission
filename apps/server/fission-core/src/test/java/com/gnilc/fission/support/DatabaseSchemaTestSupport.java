package com.gnilc.fission.support;

import org.springframework.core.io.Resource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 供隔离 MySQL 的结构测试重建 schema 和顺序执行部署脚本，不使用业务数据库。 */
public final class DatabaseSchemaTestSupport {
    private DatabaseSchemaTestSupport() {
    }

    /** 检查 test profile、显式清理开关及本地测试库名后删表；调用方仍须提供专用 Testcontainers 数据源。 */
    public static void dropAllTables(JdbcTemplate jdbc, Environment environment) {
        if (Arrays.stream(environment.getActiveProfiles()).noneMatch("test"::equals)) {
            throw new IllegalStateException("Refusing schema cleanup outside the test profile");
        }
        if (!environment.getProperty("app.test.cleanup.enabled", Boolean.class, false)) {
            throw new IllegalStateException(
                    "Refusing schema cleanup without app.test.cleanup.enabled");
        }
        jdbc.execute((Connection connection) -> {
            String jdbcUrl = connection.getMetaData().getURL();
            if (!(jdbcUrl.contains("localhost")
                    || jdbcUrl.contains("127.0.0.1")
                    || jdbcUrl.contains("testcontainers"))
                    || !connection.getCatalog().endsWith("_test")) {
                throw new IllegalStateException(
                        "Refusing schema cleanup for non-test MySQL database " + jdbcUrl);
            }
            List<String> tables = new ArrayList<>();
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery("""
                         SELECT table_name
                           FROM information_schema.tables
                          WHERE table_schema = DATABASE()
                            AND table_type = 'BASE TABLE'
                         """)) {
                while (rows.next()) {
                    tables.add(rows.getString(1));
                }
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                try {
                    for (String table : tables) {
                        statement.execute("DROP TABLE `" + table.replace("`", "``") + "`");
                    }
                } finally {
                    statement.execute("SET FOREIGN_KEY_CHECKS = 1");
                }
            }
            return null;
        });
    }

    /** 在同一连接按脚本顺序执行，保留会话变量、临时表与 DELIMITER；首个错误直接终止，不承诺回滚 DDL。 */
    public static void runMysqlScript(JdbcTemplate jdbc, Resource resource) {
        String script;
        try {
            script = resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read SQL resource " + resource, exception);
        }

        jdbc.execute((Connection connection) -> {
            executeStatements(connection, script);
            return null;
        });
    }

    /** 支持本仓库以行尾分隔符结束语句的脚本格式；不是通用 MySQL 词法解析器。 */
    private static void executeStatements(Connection connection, String script) throws SQLException {
        String delimiter = ";";
        StringBuilder sql = new StringBuilder();
        for (String line : script.split("\\R", -1)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("DELIMITER ")) {
                delimiter = trimmed.substring("DELIMITER ".length()).trim();
                continue;
            }
            sql.append(line).append('\n');
            if (!line.stripTrailing().endsWith(delimiter)) {
                continue;
            }

            int delimiterIndex = sql.lastIndexOf(delimiter);
            String statementSql = sql.substring(0, delimiterIndex).trim();
            sql.setLength(0);
            if (!statementSql.isEmpty()) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute(statementSql);
                }
            }
        }
        if (!sql.toString().trim().isEmpty()) {
            throw new IllegalStateException("SQL resource ended before delimiter " + delimiter);
        }
    }
}
