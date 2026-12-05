package com.jeff.bis.it;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 达梦集成测试模式的辅助：连接测试模式 {@code BIS_IT}、准备一张未登记的表。
 *
 * <p>清空测试模式由 {@code deploy/init-db.sh --test} 负责（只清 {@link #SCHEMA}，
 * 且清空后由后端启动时的迁移器重建全部结构），测试代码本身不执行任何 DDL 以外的清理，
 * 更不会碰业务模式 {@code BIS}。
 *
 * <p>连接使用迁移账号，口令来自 {@code deploy/.env}（由验收命令
 * {@code set -a && . ../deploy/.env && set +a} 注入环境变量）。
 */
final class DmTestSchema {

    /** 独立的集成测试模式；与业务模式 BIS 隔离 */
    static final String SCHEMA = "BIS_IT";

    /** 未在数据范围登记表里登记的表，用于验证「未登记即报错」 */
    static final String UNREGISTERED_TABLE = "IT_UNREGISTERED";

    private DmTestSchema() {
    }

    /**
     * 建一张未登记的表并写入一行。在后端启动、迁移完成之后调用（迁移不会改动它）。
     */
    static void createUnregisteredTable() {
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            try {
                statement.execute("DROP TABLE " + UNREGISTERED_TABLE);
            } catch (SQLException ignored) {
                // 首次运行时表不存在
            }
            statement.execute("CREATE TABLE " + UNREGISTERED_TABLE + " (ID BIGINT NOT NULL)");
            statement.execute("INSERT INTO " + UNREGISTERED_TABLE + " (ID) VALUES (1)");
        } catch (SQLException ex) {
            throw new IllegalStateException("准备未登记表 " + UNREGISTERED_TABLE + " 失败：" + ex.getMessage(), ex);
        }
    }

    static Connection open() throws SQLException {
        return DriverManager.getConnection(jdbcUrl(), requireEnv("BIS_MIG_USER"), requireEnv("BIS_MIG_PASSWORD"));
    }

    static String jdbcUrl() {
        return "jdbc:dm://" + env("BIS_DB_HOST", "127.0.0.1") + ":" + env("BIS_DB_PORT", "5236")
                + "?schema=" + SCHEMA;
    }

    private static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少环境变量 " + name
                    + "：请先执行 set -a && . ../deploy/.env && set +a 再运行集成测试");
        }
        return value;
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
