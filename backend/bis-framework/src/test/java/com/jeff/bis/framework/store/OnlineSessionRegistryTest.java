package com.jeff.bis.framework.store;

import com.jeff.bis.framework.common.BisAppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

/**
 * 在线会话登记单元测试：登记写入、失效会话在读取时清理、强制下线。
 */
@ExtendWith(MockitoExtension.class)
class OnlineSessionRegistryTest {

    private static final String KEY = "bis:online";

    @Mock
    private KeyValueStore store;

    @Mock
    private ObjectProvider<SessionRepository<?>> sessionRepositoryProvider;

    @Mock
    private SessionRepository<Session> sessionRepository;

    @Mock
    private Session liveSession;

    private OnlineSessionRegistry registry;

    @BeforeEach
    void setUp() {
        BisAppProperties appProperties = new BisAppProperties();
        appProperties.afterPropertiesSet();
        registry = new OnlineSessionRegistry(store, sessionRepositoryProvider, appProperties);
    }

    @Test
    void registerWritesHashFieldUnderApplicationNamespace() {
        registry.register("s1", 1L, "tom", "汤姆");

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(store).hset(org.mockito.ArgumentMatchers.eq(KEY), org.mockito.ArgumentMatchers.eq("s1"), json.capture());
        assertThat(json.getValue()).contains("\"userId\":1").contains("\"username\":\"tom\"").contains("\"sessionId\":\"s1\"");
        verify(store, never()).hgetall(anyString());
    }

    @Test
    void listActiveDropsSessionsThatNoLongerExist() {
        when(store.hgetall(KEY)).thenReturn(new LinkedHashMap<>(Map.of(
                "live", entry("live", 1L, "tom"),
                "dead", entry("dead", 2L, "jerry"))));
        doReturn(sessionRepository).when(sessionRepositoryProvider).getIfAvailable();
        when(sessionRepository.findById("live")).thenReturn(liveSession);
        when(sessionRepository.findById("dead")).thenReturn(null);

        List<OnlineSessionRegistry.OnlineSession> active = registry.listActive();

        assertThat(active).extracting(OnlineSessionRegistry.OnlineSession::sessionId).containsExactly("live");
        assertThat(active.get(0).username()).isEqualTo("tom");
        verify(store).hdel(KEY, "dead");
    }

    @Test
    void listActiveTreatsMissingRepositoryAsAllExpired() {
        when(store.hgetall(KEY)).thenReturn(Map.of("s1", entry("s1", 1L, "tom")));
        when(sessionRepositoryProvider.getIfAvailable()).thenReturn(null);

        assertThat(registry.listActive()).isEmpty();
        verify(store).hdel(KEY, "s1");
    }

    @Test
    void expireDeletesSessionThenRegistration() {
        doReturn(sessionRepository).when(sessionRepositoryProvider).getIfAvailable();
        when(store.hdel(KEY, "s1")).thenReturn(1L);

        assertThat(registry.expire("s1")).isTrue();

        // 先使会话失效，再移除登记
        InOrder order = inOrder(sessionRepository, store);
        order.verify(sessionRepository).deleteById("s1");
        order.verify(store).hdel(KEY, "s1");
    }

    @Test
    void expireReturnsFalseWhenNotRegistered() {
        // 登记项不存在时不读取会话，仓库桩设为宽松
        lenient().doReturn(sessionRepository).when(sessionRepositoryProvider).getIfAvailable();
        when(store.hdel(KEY, "s1")).thenReturn(0L);

        assertThat(registry.expire("s1")).isFalse();
    }

    @Test
    void removeIgnoresNullSessionId() {
        registry.remove(null);

        verify(store, never()).hdel(anyString(), anyString());
    }

    /** 与 OnlineSessionRegistry 序列化格式一致的登记项 */
    private static String entry(String sessionId, Long userId, String username) {
        return json(sessionId, userId, username);
    }

    private static String json(String sessionId, Long userId, String username) {
        return "{\"sessionId\":\"" + sessionId + "\",\"userId\":" + userId + ",\"username\":\"" + username
                + "\",\"displayName\":\"x\",\"loginTime\":\"2026-12-05T10:00:00Z\"}";
    }
}
