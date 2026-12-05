package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BisAppProperties;
import com.jeff.bis.framework.security.BisSecurityProperties;
import com.jeff.bis.system.service.LoginLockService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 基于 Redis 的登录失败锁定实现。
 *
 * <p>键：{@code <应用标识>:login:fail:<username>}（失败计数，窗口为锁定时长）、
 * {@code <应用标识>:login:lock:<username>}（锁定标记，TTL 为锁定时长）。应用标识见 {@link BisAppProperties}。
 */
@Service
public class LoginLockServiceImpl implements LoginLockService {

    private static final String FAIL_KEY_SUFFIX = "login:fail:";
    private static final String LOCK_KEY_SUFFIX = "login:lock:";
    private static final String LOCK_VALUE = "1";
    private static final int MAX_USERNAME_KEY_LENGTH = 64;

    private final StringRedisTemplate redisTemplate;
    private final BisSecurityProperties securityProperties;
    private final BisAppProperties appProperties;

    public LoginLockServiceImpl(StringRedisTemplate redisTemplate,
                                BisSecurityProperties securityProperties,
                                BisAppProperties appProperties) {
        this.redisTemplate = redisTemplate;
        this.securityProperties = securityProperties;
        this.appProperties = appProperties;
    }

    @Override
    public long remainingLockSeconds(String username) {
        Long ttl = redisTemplate.getExpire(lockKey(username), TimeUnit.SECONDS);
        return ttl == null || ttl <= 0 ? 0 : ttl;
    }

    @Override
    public void recordFailure(String username) {
        int maxFailAttempts = Math.max(1, securityProperties.getLogin().getMaxFailAttempts());
        Duration lockDuration = Duration.ofMinutes(Math.max(1, securityProperties.getLogin().getLockMinutes()));
        String failKey = failKey(username);
        Long incremented = redisTemplate.opsForValue().increment(failKey);
        long current = incremented == null ? 1 : incremented;
        if (current == 1) {
            redisTemplate.expire(failKey, lockDuration);
        }
        if (current >= maxFailAttempts) {
            redisTemplate.opsForValue().set(lockKey(username), LOCK_VALUE, lockDuration);
            redisTemplate.delete(failKey);
        }
    }

    @Override
    public void clear(String username) {
        redisTemplate.delete(List.of(failKey(username), lockKey(username)));
    }

    private String failKey(String username) {
        return appProperties.redisNamespace() + FAIL_KEY_SUFFIX + keySuffix(username);
    }

    private String lockKey(String username) {
        return appProperties.redisNamespace() + LOCK_KEY_SUFFIX + keySuffix(username);
    }

    private String keySuffix(String username) {
        String normalized = username == null ? "" : username.trim();
        return normalized.length() <= MAX_USERNAME_KEY_LENGTH
                ? normalized
                : normalized.substring(0, MAX_USERNAME_KEY_LENGTH);
    }
}
