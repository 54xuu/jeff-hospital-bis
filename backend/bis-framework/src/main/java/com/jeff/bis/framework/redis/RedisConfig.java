package com.jeff.bis.framework.redis;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 配置：提供键为字符串、值为 JSON 的 {@link RedisTemplate}，供缓存与业务键值使用。
 *
 * <p>只在 {@code BIS_STORE_TYPE=redis}（默认）时装配；内存模式（{@code memory}）不会创建 Redis 连接工厂。
 *
 * <p>连接参数在 {@code application.yaml} 的 {@code spring.data.redis.*} 中声明，口令来自环境变量。
 * 会话存储由 Spring Session Data Redis 独立管理；Cookie 名与 Redis 键前缀由应用标识派生（见 {@link com.jeff.bis.framework.common.BisAppProperties}）。
 */
@Configuration
public class RedisConfig {

    @Bean
    @ConditionalOnProperty(name = "bis.store.type", havingValue = "redis", matchIfMissing = true)
    public RedisTemplate<String, Object> bisRedisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        StringRedisSerializer keySerializer = new StringRedisSerializer();
        GenericJacksonJsonRedisSerializer valueSerializer = GenericJacksonJsonRedisSerializer.builder().build();
        template.setKeySerializer(keySerializer);
        template.setHashKeySerializer(keySerializer);
        template.setValueSerializer(valueSerializer);
        template.setHashValueSerializer(valueSerializer);
        template.afterPropertiesSet();
        return template;
    }
}
