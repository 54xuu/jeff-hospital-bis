package com.jeff.bis.server.health;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.migration.SchemaVersionRepository;
import com.jeff.bis.framework.store.BisStoreProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.RedisCommands;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 健康检查单元测试：匿名端点只返回 status，依赖细节只在需登录的 details 中返回；
 * 内存模式不探测 Redis，也不返回 redis 字段。
 */
@ExtendWith(MockitoExtension.class)
class HealthControllerTest {

    @Mock
    private DataSource dataSource;

    @Mock
    private Connection connection;

    @Mock
    private ObjectProvider<RedisConnectionFactory> redisConnectionFactory;

    @Mock
    private RedisConnectionFactory factory;

    @Mock
    private RedisConnection redisConnection;

    @Mock
    private RedisCommands redisCommands;

    @Mock
    private SchemaVersionRepository schemaVersionRepository;

    private BisStoreProperties storeProperties;

    private HealthController controller;

    @BeforeEach
    void setUp() {
        storeProperties = new BisStoreProperties();
        controller = new HealthController(dataSource, redisConnectionFactory, storeProperties, schemaVersionRepository);
    }

    @Test
    void anonymousHealthOnlyExposesStatus() throws Exception {
        useRedisMode();
        stubDatabase(true);
        stubRedis("PONG");

        ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.health();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().get("status")).isEqualTo("UP");
        assertThat(response.getBody().getData().keySet()).containsExactly("status");
    }

    @Test
    void anonymousHealthReturns503WhenDependencyIsDown() throws Exception {
        stubDatabase(false);

        ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.health();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().get("status")).isEqualTo("DOWN");
        assertThat(response.getBody().getData().keySet()).containsExactly("status");
    }

    @Test
    void detailsExposeDependencyStatesInRedisMode() throws Exception {
        useRedisMode();
        stubDatabase(true);
        stubRedis("PONG");
        when(schemaVersionRepository.findApplied(connection)).thenReturn(Map.of());

        ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.details();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        Map<String, Object> data = response.getBody().getData();
        assertThat(data.get("status")).isEqualTo("UP");
        assertThat(data.get("store")).isEqualTo("redis");
        assertThat(data.get("database")).isEqualTo("UP");
        assertThat(data.get("redis")).isEqualTo("UP");
        assertThat(data).containsKeys("application", "schemaVersion", "timestamp");
    }

    @Test
    void redisModeIsDownWhenConnectionFactoryIsMissing() throws Exception {
        useRedisMode();
        stubDatabase(true);
        when(redisConnectionFactory.getIfAvailable()).thenReturn(null);

        assertThat(controller.health().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void memoryModeSkipsRedisAndOmitsRedisField() throws Exception {
        storeProperties.setType(BisStoreProperties.MEMORY);
        stubDatabase(true);
        when(schemaVersionRepository.findApplied(connection)).thenReturn(Map.of());

        ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.details();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        Map<String, Object> data = response.getBody().getData();
        assertThat(data.get("status")).isEqualTo("UP");
        assertThat(data.get("store")).isEqualTo("memory");
        assertThat(data.get("database")).isEqualTo("UP");
        assertThat(data).doesNotContainKey("redis");
        assertThat(controller.health().getStatusCode()).isEqualTo(HttpStatus.OK);
        verifyNoInteractions(factory);
    }

    private void useRedisMode() {
        when(redisConnectionFactory.getIfAvailable()).thenReturn(factory);
    }

    private void stubDatabase(boolean valid) throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(valid);
    }

    private void stubRedis(String ping) {
        when(factory.getConnection()).thenReturn(redisConnection);
        when(redisConnection.commands()).thenReturn(redisCommands);
        when(redisCommands.ping()).thenReturn(ping);
    }
}
