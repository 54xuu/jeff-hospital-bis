package com.jeff.bis.server.health;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.migration.AppliedVersion;
import com.jeff.bis.framework.migration.MigrationScriptLoader;
import com.jeff.bis.framework.migration.SchemaVersionRepository;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查端点：{@code GET /api/health}。
 *
 * <p>返回统一响应信封，{@code data} 中包含数据库、Redis 与迁移版本状态；任一依赖不可用时返回 HTTP 503。
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final String UP = "UP";
    private static final String DOWN = "DOWN";

    private final DataSource dataSource;
    private final RedisConnectionFactory redisConnectionFactory;
    private final SchemaVersionRepository schemaVersionRepository;

    public HealthController(DataSource dataSource,
                            RedisConnectionFactory redisConnectionFactory,
                            SchemaVersionRepository schemaVersionRepository) {
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.schemaVersionRepository = schemaVersionRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        String database = checkDatabase();
        String redis = checkRedis();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", UP.equals(database) && UP.equals(redis) ? UP : DOWN);
        data.put("application", "bis-server");
        data.put("database", database);
        data.put("redis", redis);
        data.put("schemaVersion", latestSchemaVersion());
        data.put("timestamp", LocalDateTime.now().toString());
        HttpStatus status = UP.equals(data.get("status")) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(ApiResponse.success(data));
    }

    private String checkDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2) ? UP : DOWN;
        } catch (Exception ex) {
            return DOWN;
        }
    }

    private String checkRedis() {
        try (RedisConnection connection = redisConnectionFactory.getConnection()) {
            return connection.commands().ping() == null ? DOWN : UP;
        } catch (Exception ex) {
            return DOWN;
        }
    }

    private String latestSchemaVersion() {
        try (Connection connection = dataSource.getConnection()) {
            return schemaVersionRepository.findApplied(connection).keySet().stream()
                    .max(Comparator.comparing(version -> version, MigrationScriptLoader::compareVersions))
                    .orElse(null);
        } catch (Exception ex) {
            return null;
        }
    }
}
