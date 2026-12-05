package com.jeff.bis.framework.migration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 受控数据库迁移器。
 *
 * <p>行为：
 * <ul>
 *   <li>使用独立数据源与独立迁移账号（{@code bis.migration.*}），与应用运行账号权限分离，且禁止使用 SYSDBA；</li>
 *   <li>启动时自建 {@code BIS_SCHEMA_VERSION} 表，按版本号升序执行未执行脚本；</li>
 *   <li>已执行版本幂等跳过，不重复执行、不重复插入初始数据；</li>
 *   <li>任一语句失败立即停止后续迁移，保留现场，输出可诊断日志并让应用启动失败；</li>
 *   <li>迁移完成后把业务模式下表的 DML 权限授予应用运行账号（{@code bis.migration.grant-to}）。</li>
 * </ul>
 *
 * <p>在 Bean 初始化阶段执行，早于 Web 容器接收请求；不使用任何 ORM 自动建表或改表。
 */
public class DatabaseMigrator implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrator.class);
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_$#]*$");
    private static final String FORBIDDEN_ACCOUNT = "SYSDBA";
    private static final int SQL_LOG_MAX_LENGTH = 500;

    private final BisMigrationProperties properties;
    private final MigrationScriptLoader scriptLoader;
    private final SchemaVersionRepository schemaVersionRepository;

    public DatabaseMigrator(BisMigrationProperties properties,
                            MigrationScriptLoader scriptLoader,
                            SchemaVersionRepository schemaVersionRepository) {
        this.properties = properties;
        this.scriptLoader = scriptLoader;
        this.schemaVersionRepository = schemaVersionRepository;
    }

    @Override
    public void afterPropertiesSet() {
        if (!properties.isEnabled()) {
            log.info("数据库迁移已关闭（bis.migration.enabled=false），跳过迁移；启动自检将校验脚本是否已全部执行");
            return;
        }
        validateProperties();
        List<MigrationScript> scripts = scriptLoader.load(properties.getLocation());
        log.info("迁移脚本目录 {} 共发现 {} 个脚本：{}", properties.getLocation(), scripts.size(),
                scripts.stream().map(MigrationScript::fileName).toList());
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(true);
            String schema = SchemaVersionRepository.currentSchema(connection);
            ensureVersionTable(connection);
            Map<String, AppliedVersion> applied = schemaVersionRepository.findApplied(connection);
            warnUnknownAppliedVersions(scripts, applied);
            warnChecksumMismatch(scripts, applied);
            List<MigrationScript> pending = scripts.stream()
                    .filter(script -> !applied.containsKey(script.version()))
                    .toList();
            log.info("迁移账号 {} 连接模式 {} 成功：已执行版本 {} 个，待执行版本 {} 个",
                    properties.getUsername(), schema, applied.size(), pending.size());
            for (MigrationScript script : pending) {
                apply(connection, script);
            }
            grantDml(connection, schema);
            if (pending.isEmpty()) {
                log.info("数据库结构已是最新，无需执行迁移脚本");
            } else {
                log.info("数据库迁移完成：本次执行 {} 个脚本", pending.size());
            }
        } catch (SQLException ex) {
            log.error("数据库迁移过程出现异常，已停止并保留现场", ex);
            throw new MigrationException("数据库迁移失败：" + ex.getMessage(), ex);
        }
    }

    private void validateProperties() {
        if (!StringUtils.hasText(properties.getUrl())) {
            throw new MigrationException("缺少迁移数据源 URL（bis.migration.url）");
        }
        if (!StringUtils.hasText(properties.getUsername())) {
            throw new MigrationException("缺少迁移账号（bis.migration.username，环境变量 BIS_MIG_USER）");
        }
        if (!StringUtils.hasText(properties.getPassword())) {
            throw new MigrationException("缺少迁移账号口令（bis.migration.password，环境变量 BIS_MIG_PASSWORD）。"
                    + "仓库不提供默认口令，请通过环境变量注入后重试。");
        }
        if (FORBIDDEN_ACCOUNT.equalsIgnoreCase(properties.getUsername().trim())) {
            throw new MigrationException("迁移账号不得使用 SYSDBA，请使用独立的迁移账号（默认 BIS_MIG）");
        }
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(properties.getUrl(), properties.getUsername(), properties.getPassword());
    }

    private void ensureVersionTable(Connection connection) throws SQLException {
        if (schemaVersionRepository.tableExists(connection)) {
            return;
        }
        log.info("版本记录表 {} 不存在，开始创建", SchemaVersionRepository.TABLE_NAME);
        schemaVersionRepository.createTable(connection);
        log.info("版本记录表 {} 创建完成", SchemaVersionRepository.TABLE_NAME);
    }

    private void warnUnknownAppliedVersions(List<MigrationScript> scripts, Map<String, AppliedVersion> applied) {
        for (AppliedVersion appliedVersion : applied.values()) {
            boolean known = scripts.stream().anyMatch(script -> script.version().equals(appliedVersion.version()));
            if (!known) {
                log.warn("数据库中存在脚本目录里没有的版本 V{}（{}），请确认脚本是否被误删",
                        appliedVersion.version(), appliedVersion.scriptName());
            }
        }
    }

    private void warnChecksumMismatch(List<MigrationScript> scripts, Map<String, AppliedVersion> applied) {
        for (MigrationScript script : scripts) {
            AppliedVersion appliedVersion = applied.get(script.version());
            if (appliedVersion == null || appliedVersion.checksum().equals(script.checksum())) {
                continue;
            }
            String message = "迁移脚本 " + script.fileName() + " 与已执行记录的校验和不一致（已执行="
                    + appliedVersion.checksum() + "，当前=" + script.checksum() + "）";
            if (properties.isFailOnChecksumMismatch()) {
                throw new MigrationException(message + "，已按 bis.migration.fail-on-checksum-mismatch=true 中止启动。"
                        + "请恢复脚本原内容或新增版本脚本。");
            }
            log.warn("{}，该版本已执行过，本次跳过（不重复执行）", message);
        }
    }

    private void apply(Connection connection, MigrationScript script) throws SQLException {
        long start = System.currentTimeMillis();
        List<String> statements = SqlScriptSplitter.split(readScript(script));
        log.info("开始执行迁移脚本 {}（{} 条语句）", script.fileName(), statements.size());
        if (statements.isEmpty()) {
            log.info("脚本 {} 不含可执行语句（仅注释），记为已执行", script.fileName());
        }
        try (Statement statement = connection.createStatement()) {
            for (int index = 0; index < statements.size(); index++) {
                String sql = statements.get(index);
                try {
                    statement.execute(sql);
                } catch (SQLException ex) {
                    log.error("迁移失败并已停止后续迁移：脚本={} 语句序号={}/{} 错误码={} 错误信息={} SQL={}",
                            script.fileName(), index + 1, statements.size(), ex.getErrorCode(), ex.getMessage(),
                            abbreviate(sql), ex);
                    throw new MigrationException("数据库迁移失败：脚本 " + script.fileName() + " 第 " + (index + 1)
                            + " 条语句执行失败（错误码 " + ex.getErrorCode() + "）：" + ex.getMessage()
                            + "。已停止后续迁移并保留现场，请修复脚本或数据库后重启应用。", ex);
                }
            }
        }
        long cost = System.currentTimeMillis() - start;
        schemaVersionRepository.record(connection, script, cost);
        log.info("迁移脚本 {} 执行成功（{} ms）", script.fileName(), cost);
    }

    private String readScript(MigrationScript script) {
        try (InputStream input = script.resource().getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new MigrationException("迁移脚本读取失败：" + script.fileName(), ex);
        }
    }

    private void grantDml(Connection connection, String schema) throws SQLException {
        String grantee = properties.getGrantTo();
        if (!StringUtils.hasText(grantee)) {
            log.info("未配置 bis.migration.grant-to，跳过为应用账号授权");
            return;
        }
        if (!IDENTIFIER_PATTERN.matcher(grantee).matches()) {
            throw new MigrationException("bis.migration.grant-to 不是合法的数据库账号名：" + grantee);
        }
        if (!IDENTIFIER_PATTERN.matcher(schema).matches()) {
            throw new MigrationException("业务模式名不合法：" + schema);
        }
        List<String> tables = listTables(connection, schema);
        try (Statement statement = connection.createStatement()) {
            for (String table : tables) {
                statement.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE " + schema + "." + table
                        + " TO " + grantee);
            }
        } catch (SQLException ex) {
            throw new MigrationException("为应用账号 " + grantee + " 授予模式 " + schema
                    + " 下表的 DML 权限失败：" + ex.getMessage(), ex);
        }
        log.info("已为应用账号 {} 授予模式 {} 下 {} 张表的 DML 权限", grantee, schema, tables.size());
    }

    private List<String> listTables(Connection connection, String schema) throws SQLException {
        List<String> tables = new ArrayList<>();
        String sql = "SELECT TABLE_NAME FROM ALL_TABLES WHERE OWNER = ? ORDER BY TABLE_NAME";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    tables.add(resultSet.getString(1));
                }
            }
        }
        return tables;
    }

    private String abbreviate(String sql) {
        String normalized = sql.replaceAll("\\s+", " ").trim();
        return normalized.length() <= SQL_LOG_MAX_LENGTH
                ? normalized
                : normalized.substring(0, SQL_LOG_MAX_LENGTH) + "...";
    }
}
