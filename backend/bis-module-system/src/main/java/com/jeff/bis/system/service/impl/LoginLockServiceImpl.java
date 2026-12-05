package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BisAppProperties;
import com.jeff.bis.framework.security.BisSecurityProperties;
import com.jeff.bis.framework.store.KeyValueStore;
import com.jeff.bis.system.service.LoginLockService;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 登录失败锁定实现：计数与锁定状态存放在 {@link KeyValueStore}，
 * 落在 Redis 还是进程内存由 {@code BIS_STORE_TYPE} 决定。
 *
 * <p>键：{@code <应用标识>:login:fail:<username>}（失败计数，窗口为锁定时长）、
 * {@code <应用标识>:login:lock:<username>}（锁定标记，TTL 为锁定时长）。应用标识见 {@link BisAppProperties}。
 */
@Service
public class LoginLockServiceImpl implements LoginLockService {

    private static final String FAIL_KEY_SUFFIX = "login:fail:";
    private static final String IP_FAIL_KEY_SUFFIX = "login:fail:ip:";
    private static final String IP_LOCK_KEY_SUFFIX = "login:lock:ip:";
    private static final String LOCK_KEY_SUFFIX = "login:lock:";
    private static final String LOCK_VALUE = "1";
    private static final int MAX_USERNAME_KEY_LENGTH = 64;

    private final KeyValueStore store;
    private final BisSecurityProperties securityProperties;
    private final BisAppProperties appProperties;

    public LoginLockServiceImpl(KeyValueStore store,
                                BisSecurityProperties securityProperties,
                                BisAppProperties appProperties) {
        this.store = store;
        this.securityProperties = securityProperties;
        this.appProperties = appProperties;
    }

    @Override
    public long remainingLockSeconds(String username) {
        long seconds = store.getExpireSeconds(lockKey(username));
        return seconds <= 0 ? 0 : seconds;
    }

    @Override
    public void recordFailure(String username) {
        int maxFailAttempts = Math.max(1, securityProperties.getLogin().getMaxFailAttempts());
        Duration lockDuration = Duration.ofMinutes(Math.max(1, securityProperties.getLogin().getLockMinutes()));
        String failKey = failKey(username);
        long current = store.increment(failKey);
        if (current == 1) {
            store.expire(failKey, lockDuration);
        }
        if (current >= maxFailAttempts) {
            store.set(lockKey(username), LOCK_VALUE, lockDuration);
            store.delete(failKey);
        }
    }

    @Override
    public void clear(String username) {
        store.delete(failKey(username), lockKey(username));
    }

    @Override
    public long remainingLockSecondsByIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return 0;
        }
        long seconds = store.getExpireSeconds(ipLockKey(clientIp));
        return seconds <= 0 ? 0 : seconds;
    }

    @Override
    public void recordFailureByIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return;
        }
        // IP 扫描的门槛比单账号略高，避免正常用户偶发输错被整片网络挡住
        int maxFailAttempts = Math.max(1, securityProperties.getLogin().getMaxIpFailAttempts());
        Duration lockDuration = Duration.ofMinutes(Math.max(1, securityProperties.getLogin().getLockMinutes()));
        String failKey = ipFailKey(clientIp);
        long current = store.increment(failKey);
        if (current == 1) {
            store.expire(failKey, lockDuration);
        }
        if (current >= maxFailAttempts) {
            store.set(ipLockKey(clientIp), LOCK_VALUE, lockDuration);
            store.delete(failKey);
        }
    }

    @Override
    public void clearByIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return;
        }
        store.delete(ipFailKey(clientIp), ipLockKey(clientIp));
    }

    private String ipFailKey(String clientIp) {
        return appProperties.redisNamespace() + IP_FAIL_KEY_SUFFIX + clientIp;
    }

    private String ipLockKey(String clientIp) {
        return appProperties.redisNamespace() + IP_LOCK_KEY_SUFFIX + clientIp;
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
