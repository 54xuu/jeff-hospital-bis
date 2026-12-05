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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
 *   <li>迁移完成后按最小权限矩阵把业务模式下表的权限同步给应用运行账号（{@code bis.migration.grant-to}）：
 *       授予矩阵内的权限，并回收迁移账号此前多授的权限。</li>
 * </ul>
 *
 * <p>在 Bean 初始化阶段执行，早于 Web 容器接收请求；不使用任何 ORM 自动建表或改表。
 */
public class DatabaseMigrator implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrator.class);
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_$#]*$");
    private static final String FORBIDDEN_ACCOUNT = "SYSDBA";
    private static final int SQL_LOG_MAX_LENGTH = 500;

    /**
     * 默认的表级 DML 权限（按字母序输出）。
     */
    static final List<String> DEFAULT_PRIVILEGES = List.of("DELETE", "INSERT", "SELECT", "UPDATE");

    /**
     * 应用账号最小权限矩阵（表名大写）：未列出的表授予 {@link #DEFAULT_PRIVILEGES}。
     *
     * <ul>
     *   <li>{@code SYS_AUDIT_LOG}：审计日志只追加，应用账号不能修改或删除已写入的记录；</li>
     *   <li>{@code BIS_SCHEMA_VERSION}：迁移版本记录只读，写入只由迁移账号完成。</li>
     * </ul>
     *
     * <p>与 {@code deploy/sql/00_init_schema.sql} 的授权同步块保持一致，修改时两处同步。
     */
    static final Map<String, List<String>> TABLE_PRIVILEGES = Map.of(
            "SYS_AUDIT_LOG", List.of("INSERT", "SELECT"),
            "BIS_SCHEMA_VERSION", List.of("SELECT"));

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

    /**
     * 按最小权限矩阵同步应用账号在业务模式各表上的 DML 权限：授予应有权限，回收此前多授的权限。
     *
     * <p>只回收迁移账号自己授出的权限；由 SYSDBA 等其他账号授出的多余权限由
     * {@code deploy/init-db.sh} 的授权同步块回收。
     */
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
        Map<String, Set<String>> granted = listGrantedPrivileges(connection, schema, grantee);
        int revoked = 0;
        try (Statement statement = connection.createStatement()) {
            for (String table : tables) {
                List<String> expected = privilegesFor(table);
                statement.execute("GRANT " + String.join(", ", expected) + " ON TABLE " + schema + "." + table
                        + " TO " + grantee);
                for (String privilege : granted.getOrDefault(table, Set.of())) {
                    if (!expected.contains(privilege)) {
                        statement.execute("REVOKE " + privilege + " ON TABLE " + schema + "." + table
                                + " FROM " + grantee);
                        log.warn("已回收应用账号 {} 在 {} 上的多余权限 {}（最小权限矩阵只允许 {}）",
                                grantee, table, privilege, expected);
                        revoked++;
                    }
                }
            }
        } catch (SQLException ex) {
            throw new MigrationException("为应用账号 " + grantee + " 同步模式 " + schema
                    + " 下表的 DML 权限失败：" + ex.getMessage(), ex);
        }
        log.info("已按最小权限矩阵为应用账号 {} 同步模式 {} 下 {} 张表的 DML 权限，回收多余权限 {} 项",
                grantee, schema, tables.size(), revoked);
    }

    /**
     * 应用账号在指定表上应持有的权限（字母序）。表名大小写不敏感。
     */
    static List<String> privilegesFor(String table) {
        return TABLE_PRIVILEGES.getOrDefault(table.toUpperCase(Locale.ROOT), DEFAULT_PRIVILEGES);
    }

    /**
     * 迁移账号自己授给应用账号的对象权限，按表分组。
     */
    private Map<String, Set<String>> listGrantedPrivileges(Connection connection, String schema, String grantee)
            throws SQLException {
        Map<String, Set<String>> granted = new HashMap<>();
        // 达梦 ALL_TAB_PRIVS 的列名为 OWNER（不是 Oracle 的 TABLE_SCHEMA）
        String sql = "SELECT TABLE_NAME, PRIVILEGE FROM ALL_TAB_PRIVS "
                + "WHERE OWNER = ? AND GRANTEE = ? AND GRANTOR = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            statement.setString(2, grantee);
            statement.setString(3, properties.getUsername().trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    granted.computeIfAbsent(resultSet.getString(1), key -> new HashSet<>())
                            .add(resultSet.getString(2));
                }
            }
        }
        return granted;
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
