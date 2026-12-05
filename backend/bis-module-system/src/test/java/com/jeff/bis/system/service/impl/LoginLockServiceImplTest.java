package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BisAppProperties;
import com.jeff.bis.framework.security.BisSecurityProperties;
import com.jeff.bis.framework.store.KeyValueStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 登录失败锁定单元测试：失败计数、达到阈值锁定、剩余时长与解除（存储为 Mock，Redis 与内存两种实现共用本逻辑）。
 */
@ExtendWith(MockitoExtension.class)
class LoginLockServiceImplTest {

    private static final String USERNAME = "tester";
    private static final String FAIL_KEY = "bis:login:fail:tester";
    private static final String LOCK_KEY = "bis:login:lock:tester";
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    @Mock
    private KeyValueStore store;

    private LoginLockServiceImpl loginLockService;

    @BeforeEach
    void setUp() {
        loginLockService = new LoginLockServiceImpl(store, securityProperties(5, 15), new BisAppProperties());
    }

    @Test
    void firstFailureStartsCountingWindow() {
        when(store.increment(FAIL_KEY)).thenReturn(1L);

        loginLockService.recordFailure(USERNAME);

        verify(store).expire(FAIL_KEY, LOCK_DURATION);
        verify(store, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void laterFailureKeepsExistingWindow() {
        when(store.increment(FAIL_KEY)).thenReturn(3L);

        loginLockService.recordFailure(USERNAME);

        verify(store, never()).expire(anyString(), any(Duration.class));
        verify(store, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void reachingThresholdLocksAccountAndClearsCounter() {
        when(store.increment(FAIL_KEY)).thenReturn(5L);

        loginLockService.recordFailure(USERNAME);

        verify(store).set(LOCK_KEY, "1", LOCK_DURATION);
        verify(store).delete(FAIL_KEY);
    }

    @Test
    void remainingLockSecondsReturnsTtl() {
        when(store.getExpireSeconds(LOCK_KEY)).thenReturn(120L);

        assertThat(loginLockService.remainingLockSeconds(USERNAME)).isEqualTo(120L);
    }

    @Test
    void remainingLockSecondsIsZeroWhenKeyMissingOrNeverExpires() {
        when(store.getExpireSeconds(LOCK_KEY)).thenReturn(KeyValueStore.KEY_NOT_FOUND, KeyValueStore.NO_EXPIRY);

        assertThat(loginLockService.remainingLockSeconds(USERNAME)).isZero();
        assertThat(loginLockService.remainingLockSeconds(USERNAME)).isZero();
    }

    @Test
    void clearRemovesCounterAndLock() {
        loginLockService.clear(USERNAME);

        verify(store).delete(FAIL_KEY, LOCK_KEY);
    }

    @Test
    void longUsernameIsTruncatedInKey() {
        String longUsername = "u".repeat(100);
        when(store.increment(eq("bis:login:fail:" + "u".repeat(64)))).thenReturn(1L);

        loginLockService.recordFailure(longUsername);

        verify(store).increment("bis:login:fail:" + "u".repeat(64));
    }

    @Test
    void keysFollowApplicationKey() {
        BisAppProperties appProperties = new BisAppProperties();
        appProperties.setKey("his_portal");
        appProperties.afterPropertiesSet();
        LoginLockServiceImpl service = new LoginLockServiceImpl(store, securityProperties(5, 15), appProperties);
        when(store.getExpireSeconds("his_portal:login:lock:tester")).thenReturn(30L);

        assertThat(service.remainingLockSeconds(USERNAME)).isEqualTo(30L);
        service.clear(USERNAME);

        verify(store).delete("his_portal:login:fail:tester", "his_portal:login:lock:tester");
    }

    private static BisSecurityProperties securityProperties(int maxFailAttempts, int lockMinutes) {
        BisSecurityProperties properties = new BisSecurityProperties();
        properties.getLogin().setMaxFailAttempts(maxFailAttempts);
        properties.getLogin().setLockMinutes(lockMinutes);
        return properties;
    }
}
