package com.jeff.bis.framework.store;

import com.jeff.bis.framework.common.BisAppProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.session.SessionRepository;

/**
 * 存储装配：按 {@code bis.store.type}（环境变量 {@code BIS_STORE_TYPE}）选择 Redis 或进程内存实现。
 *
 * <ul>
 *   <li>{@code redis}（默认）：键值存储走 Redis；会话由 Spring Session Data Redis 自动装配；</li>
 *   <li>{@code memory}：键值存储保存在进程内存，不需要任何 Redis 连接参数；
 *       会话仓库与 Spring Session 过滤器由 {@link MemorySessionConfig} 装配。</li>
 * </ul>
 * 内存模式下 Redis 的自动配置在 {@code store-memory} 配置档里被整体排除。
 */
@Configuration
@EnableConfigurationProperties(BisStoreProperties.class)
public class StoreConfig {

    @Bean
    @ConditionalOnProperty(name = "bis.store.type", havingValue = BisStoreProperties.REDIS, matchIfMissing = true)
    public KeyValueStore redisKeyValueStore(StringRedisTemplate redisTemplate) {
        return new RedisKeyValueStore(redisTemplate);
    }

    @Bean
    @ConditionalOnProperty(name = "bis.store.type", havingValue = BisStoreProperties.MEMORY)
    public KeyValueStore memoryKeyValueStore(BisStoreProperties storeProperties) {
        return new MemoryKeyValueStore(storeProperties.getMaxEntries());
    }

    @Bean
    public OnlineSessionRegistry onlineSessionRegistry(KeyValueStore keyValueStore,
                                                       ObjectProvider<SessionRepository<?>> sessionRepository,
                                                       BisAppProperties appProperties) {
        return new OnlineSessionRegistry(keyValueStore, sessionRepository, appProperties);
    }
}
