package com.jeff.bis.framework.store;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import org.springframework.session.MapSession;
import org.springframework.session.SessionRepository;

import java.time.Duration;
import java.time.Instant;

/**
 * 进程内会话仓库（{@code BIS_STORE_TYPE=memory}）：与 Redis 会话相同的接口和语义。
 *
 * <p>不直接使用 Spring Session 自带的 {@code MapSessionRepository}，因为它不会让会话过期：
 * 会话永不过期既不安全，也会随登录次数无界占用内存。本仓库按每个会话自己的
 * {@code maxInactiveInterval} 与最后一次访问时间计算过期时间，从而支持滑动过期：
 * 每个请求结束时 Spring Session 都会调用 {@link #save(MapSession)}，过期时间随之顺延。
 *
 * <p>读写都返回或保存副本，与 Spring Session 的各个仓库实现保持一致：并发的多个请求各自持有自己的副本，
 * 互不干扰，最后一次保存生效；更换会话 ID 后保存时旧 ID 立即失效，防止会话固定攻击。
 *
 * <p>仅适用于单实例部署：后端重启后会话全部失效，用户需要重新登录。
 */
public final class InMemorySessionRepository implements SessionRepository<MapSession> {

    private final Cache<String, MapSession> sessions;
    private final Duration defaultMaxInactiveInterval;

    public InMemorySessionRepository(Duration defaultMaxInactiveInterval, long maxSessions) {
        this.defaultMaxInactiveInterval = defaultMaxInactiveInterval;
        this.sessions = Caffeine.newBuilder()
                .maximumSize(maxSessions)
                .expireAfter(new Expiry<String, MapSession>() {
                    @Override
                    public long expireAfterCreate(String key, MapSession session, long currentTime) {
                        return remainingNanos(session);
                    }

                    @Override
                    public long expireAfterUpdate(String key, MapSession session, long currentTime,
                                                  long currentDuration) {
                        return remainingNanos(session);
                    }

                    @Override
                    public long expireAfterRead(String key, MapSession session, long currentTime,
                                                long currentDuration) {
                        // 续期只由 save 触发，读取不改变过期时间
                        return currentDuration;
                    }
                })
                .build();
    }

    @Override
    public MapSession createSession() {
        MapSession session = new MapSession();
        if (defaultMaxInactiveInterval != null) {
            session.setMaxInactiveInterval(defaultMaxInactiveInterval);
        }
        return session;
    }

    @Override
    public void save(MapSession session) {
        if (session == null) {
            throw new IllegalArgumentException("session must not be null");
        }
        // 会话 ID 被更换过（登录时防会话固定）：旧 ID 对应的会话随即作废
        if (!session.getId().equals(session.getOriginalId())) {
            sessions.invalidate(session.getOriginalId());
        }
        sessions.put(session.getId(), new MapSession(session));
    }

    @Override
    public MapSession findById(String id) {
        if (id == null) {
            return null;
        }
        MapSession stored = sessions.getIfPresent(id);
        if (stored == null) {
            return null;
        }
        if (stored.isExpired()) {
            sessions.invalidate(id);
            return null;
        }
        return new MapSession(stored);
    }

    @Override
    public void deleteById(String id) {
        if (id != null) {
            sessions.invalidate(id);
        }
    }

    /**
     * 当前会话数，供监控与测试使用。容量淘汰由缓存延后执行，这里先完成待处理的清理再计数，
     * 因此返回值不会超过构造时设置的上限。
     */
    public long estimatedSize() {
        sessions.cleanUp();
        return sessions.estimatedSize();
    }

    /**
     * 距离会话过期还剩多少纳秒；{@code maxInactiveInterval} 为负表示永不过期。
     */
    private static long remainingNanos(MapSession session) {
        Duration maxInactive = session.getMaxInactiveInterval();
        if (maxInactive == null || maxInactive.isNegative()) {
            return Long.MAX_VALUE;
        }
        long elapsedNanos = Duration.between(session.getLastAccessedTime(), Instant.now()).toNanos();
        return Math.max(maxInactive.toNanos() - elapsedNanos, 1L);
    }
}
