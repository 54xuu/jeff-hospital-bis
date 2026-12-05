package com.jeff.bis.server.health;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.migration.MigrationScriptLoader;
import com.jeff.bis.framework.migration.SchemaVersionRepository;
import com.jeff.bis.framework.store.BisStoreProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 健康检查端点。
 *
 * <ul>
 *   <li>{@code GET /api/health}：匿名可访问，供负载均衡与监控探活，只返回 {@code status}，
 *       不暴露数据库、缓存、迁移版本等依赖细节；任一依赖不可用时返回 HTTP 503；</li>
 *   <li>{@code GET /api/health/details}：需登录，返回存储类型、各依赖状态与最新迁移版本，供运维排障。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final String UP = "UP";
    private static final String DOWN = "DOWN";

    private final DataSource dataSource;
    private final ObjectProvider<RedisConnectionFactory> redisConnectionFactory;
    private final BisStoreProperties storeProperties;
    private final SchemaVersionRepository schemaVersionRepository;

    public HealthController(DataSource dataSource,
                            ObjectProvider<RedisConnectionFactory> redisConnectionFactory,
                            BisStoreProperties storeProperties,
                            SchemaVersionRepository schemaVersionRepository) {
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.storeProperties = storeProperties;
        this.schemaVersionRepository = schemaVersionRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        boolean up = isUp();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", up ? UP : DOWN);
        HttpStatus status = up ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(ApiResponse.success(data));
    }

    @GetMapping("/details")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> details() {
        String database = checkDatabase();
        String redis = checkRedis();
        boolean up = UP.equals(database) && redisCheckedOrUp(redis);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", up ? UP : DOWN);
        data.put("application", "bis-server");
        data.put("store", storeProperties.getType());
        data.put("database", database);
        // 内存模式没有 Redis，不返回该字段
        if (storeProperties.isRedis()) {
            data.put("redis", redis);
        }
        data.put("schemaVersion", latestSchemaVersion());
        data.put("timestamp", LocalDateTime.now().toString());
        HttpStatus status = up ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(ApiResponse.success(data));
    }

    private boolean isUp() {
        return UP.equals(checkDatabase()) && redisCheckedOrUp(checkRedis());
    }

    /**
     * 内存模式不使用 Redis（{@code redis} 为 {@code null}）时视为通过。
     */
    private boolean redisCheckedOrUp(String redis) {
        return storeProperties.isRedis() ? UP.equals(redis) : true;
    }

    private String checkDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2) ? UP : DOWN;
        } catch (Exception ex) {
            return DOWN;
        }
    }

    /**
     * Redis 连通状态；内存模式返回 {@code null} 表示不适用。
     */
    private String checkRedis() {
        if (!storeProperties.isRedis()) {
            return null;
        }
        RedisConnectionFactory factory = redisConnectionFactory.getIfAvailable();
        if (factory == null) {
            return DOWN;
        }
        try (RedisConnection connection = factory.getConnection()) {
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
