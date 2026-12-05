package com.jeff.bis.framework.store;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 基于 Redis 的键值存储实现。
 */
public final class RedisKeyValueStore implements KeyValueStore {

    private final StringRedisTemplate redisTemplate;

    public RedisKeyValueStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public String get(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    @Override
    public void set(String key, String value, Duration ttl) {
        if (ttl == null) {
            redisTemplate.opsForValue().set(key, value);
        } else {
            redisTemplate.opsForValue().set(key, value, ttl);
        }
    }

    @Override
    public long increment(String key) {
        Long value = redisTemplate.opsForValue().increment(key);
        return value == null ? 0 : value;
    }

    @Override
    public boolean expire(String key, Duration ttl) {
        return Boolean.TRUE.equals(redisTemplate.expire(key, ttl));
    }

    @Override
    public long getExpireSeconds(String key) {
        Long seconds = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        return seconds == null ? KEY_NOT_FOUND : seconds;
    }

    @Override
    public long delete(String... keys) {
        List<String> keyList = Arrays.asList(keys);
        if (keyList.isEmpty()) {
            return 0;
        }
        Long deleted = redisTemplate.delete(keyList);
        return deleted == null ? 0 : deleted;
    }

    @Override
    public void hset(String key, String field, String value) {
        redisTemplate.<String, String>opsForHash().put(key, field, value);
    }

    @Override
    public Map<String, String> hgetall(String key) {
        return redisTemplate.<String, String>opsForHash().entries(key);
    }

    @Override
    public long hdel(String key, String... fields) {
        if (fields.length == 0) {
            return 0;
        }
        Long deleted = redisTemplate.<String, String>opsForHash().delete(key, Arrays.asList(fields).toArray());
        return deleted == null ? 0 : deleted;
    }
}
