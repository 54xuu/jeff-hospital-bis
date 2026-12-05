package com.jeff.bis.server.startup;

import com.jeff.bis.framework.migration.AppliedVersion;
import com.jeff.bis.framework.migration.BisMigrationProperties;
import com.jeff.bis.framework.migration.MigrationScript;
import com.jeff.bis.framework.migration.MigrationScriptLoader;
import com.jeff.bis.framework.migration.SchemaVersionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * 启动自检：数据库连通、迁移状态、Redis 连通。任一项失败即启动失败并给出中文错误。
 *
 * <p>在全部单例就绪后、Web 容器接收请求前执行。
 */
@Component
public class StartupSelfCheck implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(StartupSelfCheck.class);
    private static final int VALIDATION_TIMEOUT_SECONDS = 5;

    private final DataSource dataSource;
    private final RedisConnectionFactory redisConnectionFactory;
    private final BisMigrationProperties migrationProperties;
    private final MigrationScriptLoader migrationScriptLoader;
    private final SchemaVersionRepository schemaVersionRepository;

    public StartupSelfCheck(DataSource dataSource,
                            RedisConnectionFactory redisConnectionFactory,
                            BisMigrationProperties migrationProperties,
                            MigrationScriptLoader migrationScriptLoader,
                            SchemaVersionRepository schemaVersionRepository) {
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.migrationProperties = migrationProperties;
        this.migrationScriptLoader = migrationScriptLoader;
        this.schemaVersionRepository = schemaVersionRepository;
    }

    @Override
    public void afterSingletonsInstantiated() {
        checkDatabase();
        checkMigrationStatus();
        checkRedis();
        log.info("启动自检通过：数据库连通、迁移状态一致、Redis 连通");
    }

    private void checkDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.isValid(VALIDATION_TIMEOUT_SECONDS)) {
                throw new IllegalStateException("启动自检失败：数据库连接校验未通过（应用账号）。");
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("启动自检失败：数据库连通异常（应用账号）。" + ex.getMessage(), ex);
        }
    }

    private void checkMigrationStatus() {
        List<MigrationScript> scripts = migrationScriptLoader.load(migrationProperties.getLocation());
        try (Connection connection = dataSource.getConnection()) {
            if (!schemaVersionRepository.tableExists(connection)) {
                throw new IllegalStateException("启动自检失败：版本记录表 " + SchemaVersionRepository.TABLE_NAME
                        + " 不存在，请开启迁移（bis.migration.enabled=true）后重启。");
            }
            Map<String, AppliedVersion> applied = schemaVersionRepository.findApplied(connection);
            List<String> missing = scripts.stream()
                    .filter(script -> !applied.containsKey(script.version()))
                    .map(MigrationScript::fileName)
                    .toList();
            if (!missing.isEmpty()) {
                throw new IllegalStateException("启动自检失败：以下迁移脚本尚未执行：" + missing
                        + "。请开启迁移（bis.migration.enabled=true）或由迁移账号补执行后重启。");
            }
            log.info("启动自检：迁移状态一致，共 {} 个版本已执行", applied.size());
        } catch (SQLException ex) {
            throw new IllegalStateException("启动自检失败：读取迁移版本表异常。" + ex.getMessage(), ex);
        }
    }

    private void checkRedis() {
        try (RedisConnection connection = redisConnectionFactory.getConnection()) {
            String pong = connection.commands().ping();
            if (pong == null) {
                throw new IllegalStateException("启动自检失败：Redis PING 无响应。");
            }
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("启动自检失败：Redis 连通异常。" + ex.getMessage(), ex);
        }
    }
}
