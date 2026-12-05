package com.jeff.bis.framework.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 迁移版本表（{@code BIS_SCHEMA_VERSION}）访问层。DDL 使用达梦原生语法，注释使用 {@code COMMENT ON}。
 *
 * <p>该表由迁移器自行创建，不纳入版本化脚本。
 */
public class SchemaVersionRepository {

    public static final String TABLE_NAME = "BIS_SCHEMA_VERSION";

    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE BIS_SCHEMA_VERSION (
                VERSION_NO   VARCHAR(64)  NOT NULL,
                SCRIPT_NAME  VARCHAR(255) NOT NULL,
                CHECKSUM     VARCHAR(64)  NOT NULL,
                APPLIED_AT   TIMESTAMP    NOT NULL,
                EXECUTION_MS BIGINT       NOT NULL,
                CONSTRAINT PK_BIS_SCHEMA_VERSION PRIMARY KEY (VERSION_NO)
            )""";

    private static final String[] COMMENT_SQLS = {
            "COMMENT ON TABLE BIS_SCHEMA_VERSION IS '数据库迁移版本记录表'",
            "COMMENT ON COLUMN BIS_SCHEMA_VERSION.VERSION_NO IS '版本号（脚本文件名 V 后的数字部分）'",
            "COMMENT ON COLUMN BIS_SCHEMA_VERSION.SCRIPT_NAME IS '脚本文件名'",
            "COMMENT ON COLUMN BIS_SCHEMA_VERSION.CHECKSUM IS '脚本内容 SHA-256 校验和'",
            "COMMENT ON COLUMN BIS_SCHEMA_VERSION.APPLIED_AT IS '执行时间'",
            "COMMENT ON COLUMN BIS_SCHEMA_VERSION.EXECUTION_MS IS '执行耗时（毫秒）'"
    };

    public boolean tableExists(Connection connection) throws SQLException {
        String sql = "SELECT COUNT(*) FROM ALL_TABLES WHERE OWNER = ? AND TABLE_NAME = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, currentSchema(connection));
            statement.setString(2, TABLE_NAME);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    public void createTable(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(CREATE_TABLE_SQL);
            for (String commentSql : COMMENT_SQLS) {
                statement.execute(commentSql);
            }
        }
    }

    public Map<String, AppliedVersion> findApplied(Connection connection) throws SQLException {
        String sql = "SELECT VERSION_NO, SCRIPT_NAME, CHECKSUM, APPLIED_AT FROM " + TABLE_NAME + " ORDER BY VERSION_NO";
        Map<String, AppliedVersion> applied = new LinkedHashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                Timestamp appliedAt = resultSet.getTimestamp("APPLIED_AT");
                applied.put(resultSet.getString("VERSION_NO"), new AppliedVersion(
                        resultSet.getString("VERSION_NO"),
                        resultSet.getString("SCRIPT_NAME"),
                        resultSet.getString("CHECKSUM"),
                        appliedAt == null ? null : appliedAt.toLocalDateTime()));
            }
        }
        return applied;
    }

    public void record(Connection connection, MigrationScript script, long executionMs) throws SQLException {
        String sql = "INSERT INTO " + TABLE_NAME
                + " (VERSION_NO, SCRIPT_NAME, CHECKSUM, APPLIED_AT, EXECUTION_MS) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, script.version());
            statement.setString(2, script.fileName());
            statement.setString(3, script.checksum());
            statement.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            statement.setLong(5, executionMs);
            statement.executeUpdate();
        }
    }

    /**
     * 当前连接的模式名（大写）。优先取 JDBC 连接信息，缺失时回退到达梦系统函数。
     */
    public static String currentSchema(Connection connection) throws SQLException {
        String schema = connection.getSchema();
        if (schema != null && !schema.isBlank()) {
            return schema.toUpperCase(Locale.ROOT);
        }
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT SYS_CONTEXT('USERENV','CURRENT_SCHEMA') FROM DUAL")) {
            resultSet.next();
            return resultSet.getString(1).toUpperCase(Locale.ROOT);
        }
    }
}
