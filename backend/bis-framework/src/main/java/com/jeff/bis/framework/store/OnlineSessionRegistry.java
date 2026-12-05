package com.jeff.bis.framework.store;

import com.jeff.bis.framework.common.BisAppProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.session.SessionRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 在线会话登记：记录每个会话属于哪个用户，供在线用户列表与强制下线使用。
 *
 * <p>登记项存在一个哈希里（键 {@code <应用标识>:online}），字段为会话 ID。
 * 会话过期（超时或进程重启）不会主动通知，因此读取在线列表时逐个核对会话是否仍然存在，
 * 并顺带清理已失效的登记项。Redis 与内存两种存储类型共用本实现。
 */
public class OnlineSessionRegistry {

    /**
     * 在线会话。
     *
     * @param sessionId   会话 ID
     * @param userId      用户 ID
     * @param username    用户名
     * @param displayName 显示名
     * @param loginTime   登录时间
     */
    public record OnlineSession(String sessionId, Long userId, String username, String displayName,
                                Instant loginTime) {
    }

    /** 每登记多少次做一次失效清理，避免长期无人打开在线列表时登记项持续累积 */
    private static final long CLEANUP_INTERVAL = 500L;

    private final KeyValueStore store;
    private final ObjectProvider<SessionRepository<?>> sessionRepository;
    private final String registryKey;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final AtomicLong registrations = new AtomicLong();

    public OnlineSessionRegistry(KeyValueStore store,
                                 ObjectProvider<SessionRepository<?>> sessionRepository,
                                 BisAppProperties appProperties) {
        this.store = store;
        this.sessionRepository = sessionRepository;
        this.registryKey = appProperties.redisNamespace() + "online";
    }

    /**
     * 登录成功后登记会话。
     */
    public void register(String sessionId, Long userId, String username, String displayName) {
        OnlineSession entry = new OnlineSession(sessionId, userId, username, displayName, Instant.now());
        store.hset(registryKey, sessionId, jsonMapper.writeValueAsString(entry));
        if (registrations.incrementAndGet() % CLEANUP_INTERVAL == 0) {
            removeExpired();
        }
    }

    /**
     * 会话结束（登出、被强制下线、账号停用）后移除登记。
     */
    public void remove(String sessionId) {
        if (sessionId != null) {
            store.hdel(registryKey, sessionId);
        }
    }

    /**
     * 当前仍然有效的在线会话，按登录时间倒序；已失效的登记项会在读取时被清理。
     */
    public List<OnlineSession> listActive() {
        return removeExpired();
    }

    /**
     * 强制下线：使会话失效并移除登记。会话不存在时返回 {@code false}。
     */
    public boolean expire(String sessionId) {
        SessionRepository<?> repository = sessionRepository.getIfAvailable();
        if (repository != null) {
            repository.deleteById(sessionId);
        }
        return store.hdel(registryKey, sessionId) > 0;
    }

    private List<OnlineSession> removeExpired() {
        SessionRepository<?> repository = sessionRepository.getIfAvailable();
        List<String> dead = new ArrayList<>();
        List<OnlineSession> active = new ArrayList<>();
        for (Map.Entry<String, String> entry : store.hgetall(registryKey).entrySet()) {
            OnlineSession parsed = parse(entry.getValue());
            if (parsed == null || repository == null || repository.findById(entry.getKey()) == null) {
                dead.add(entry.getKey());
            } else {
                active.add(parsed);
            }
        }
        if (!dead.isEmpty()) {
            store.hdel(registryKey, dead.toArray(String[]::new));
        }
        active.sort(Comparator.comparing(OnlineSession::loginTime).reversed());
        return active;
    }

    private OnlineSession parse(String json) {
        try {
            return jsonMapper.readValue(json, OnlineSession.class);
        } catch (JacksonException ex) {
            return null;
        }
    }
}
