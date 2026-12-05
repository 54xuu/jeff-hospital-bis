package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BisAppProperties;
import com.jeff.bis.framework.security.BisSecurityProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 登录失败锁定单元测试：失败计数、达到阈值锁定、剩余时长与解除。
 */
@ExtendWith(MockitoExtension.class)
class LoginLockServiceImplTest {

    private static final String USERNAME = "tester";
    private static final String FAIL_KEY = "bis:login:fail:tester";
    private static final String LOCK_KEY = "bis:login:lock:tester";
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private LoginLockServiceImpl loginLockService;

    @BeforeEach
    void setUp() {
        BisSecurityProperties properties = new BisSecurityProperties();
        properties.getLogin().setMaxFailAttempts(5);
        properties.getLogin().setLockMinutes(15);
        loginLockService = new LoginLockServiceImpl(redisTemplate, properties, new BisAppProperties());
    }

    @Test
    void firstFailureStartsCountingWindow() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(FAIL_KEY)).thenReturn(1L);

        loginLockService.recordFailure(USERNAME);

        verify(redisTemplate).expire(FAIL_KEY, LOCK_DURATION);
        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void reachingThresholdLocksAccountAndClearsCounter() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(FAIL_KEY)).thenReturn(5L);

        loginLockService.recordFailure(USERNAME);

        verify(valueOperations).set(LOCK_KEY, "1", LOCK_DURATION);
        verify(redisTemplate).delete(FAIL_KEY);
    }

    @Test
    void remainingLockSecondsReturnsTtl() {
        when(redisTemplate.getExpire(LOCK_KEY, TimeUnit.SECONDS)).thenReturn(120L);

        assertThat(loginLockService.remainingLockSeconds(USERNAME)).isEqualTo(120L);
    }

    @Test
    void remainingLockSecondsIsZeroWhenKeyMissing() {
        when(redisTemplate.getExpire(LOCK_KEY, TimeUnit.SECONDS)).thenReturn(-2L);

        assertThat(loginLockService.remainingLockSeconds(USERNAME)).isZero();
    }

    @Test
    void clearRemovesCounterAndLock() {
        loginLockService.clear(USERNAME);

        verify(redisTemplate).delete(List.of(FAIL_KEY, LOCK_KEY));
    }

    @Test
    void longUsernameIsTruncatedInRedisKey() {
        String longUsername = "u".repeat(100);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(eq("bis:login:fail:" + "u".repeat(64)))).thenReturn(1L);

        loginLockService.recordFailure(longUsername);

        verify(valueOperations).increment("bis:login:fail:" + "u".repeat(64));
    }

    @Test
    void keysFollowApplicationKey() {
        BisSecurityProperties properties = new BisSecurityProperties();
        properties.getLogin().setMaxFailAttempts(5);
        properties.getLogin().setLockMinutes(15);
        BisAppProperties appProperties = new BisAppProperties();
        appProperties.setKey("his_portal");
        appProperties.afterPropertiesSet();
        LoginLockServiceImpl service = new LoginLockServiceImpl(redisTemplate, properties, appProperties);
        when(redisTemplate.getExpire("his_portal:login:lock:tester", TimeUnit.SECONDS)).thenReturn(30L);

        assertThat(service.remainingLockSeconds(USERNAME)).isEqualTo(30L);
        service.clear(USERNAME);

        verify(redisTemplate).delete(List.of("his_portal:login:fail:tester", "his_portal:login:lock:tester"));
    }
}
