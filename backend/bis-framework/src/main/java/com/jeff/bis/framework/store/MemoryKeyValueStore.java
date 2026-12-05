package com.jeff.bis.framework.store;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 基于进程内存的键值存储实现（{@code BIS_STORE_TYPE=memory}）。
 *
 * <p>用有界缓存保存条目，过期时间在读写时惰性判断，语义与 Redis 保持一致。
 * 条目总数有上限，超出后按容量淘汰；后端重启后数据全部丢失。
 */
public final class MemoryKeyValueStore implements KeyValueStore {

    /** 过期时间戳为 0 表示永不过期 */
    private static final long NEVER = 0L;

    /**
     * 缓存条目：值为字符串或哈希二者之一；不可变，写入时整体替换以保证线程安全。
     */
    private record Entry(String value, Map<String, String> hash, long expireAtMillis) {
        boolean neverExpires() {
            return expireAtMillis == NEVER;
        }

        boolean hasExpired(long nowMillis) {
            return !neverExpires() && expireAtMillis <= nowMillis;
        }
    }

    private static final Entry EMPTY_ENTRY = new Entry(null, Map.of(), NEVER);

    private final Cache<String, Entry> cache;

    public MemoryKeyValueStore(long maxEntries) {
        this.cache = Caffeine.newBuilder().maximumSize(maxEntries).build();
    }

    @Override
    public String get(String key) {
        Entry entry = liveEntry(key);
        return entry == null ? null : entry.value();
    }

    @Override
    public void set(String key, String value, Duration ttl) {
        cache.put(key, new Entry(Objects.requireNonNull(value, "value"), Map.of(), expireAt(ttl)));
    }

    @Override
    public long increment(String key) {
        AtomicLong result = new AtomicLong();
        map().compute(key, (ignored, entry) -> {
            if (!isLive(entry)) {
                result.set(1);
                return new Entry("1", Map.of(), NEVER);
            }
            if (entry.value() == null) {
                throw new IllegalStateException("自增失败：键 " + key + " 不是字符串类型");
            }
            long next;
            try {
                next = Long.parseLong(entry.value() == null ? "0" : entry.value()) + 1;
            } catch (NumberFormatException ex) {
                throw new IllegalStateException("自增失败：键 " + key + " 的值不是整数：" + entry.value(), ex);
            }
            result.set(next);
            return new Entry(String.valueOf(next), entry.hash(), entry.expireAtMillis());
        });
        return result.get();
    }

    @Override
    public boolean expire(String key, Duration ttl) {
        return map().computeIfPresent(key, (ignored, entry) -> isLive(entry)
                ? new Entry(entry.value(), entry.hash(), expireAt(ttl))
                : null) != null;
    }

    @Override
    public long getExpireSeconds(String key) {
        Entry entry = cache.getIfPresent(key);
        if (!isLive(entry)) {
            return KEY_NOT_FOUND;
        }
        if (entry.neverExpires()) {
            return NO_EXPIRY;
        }
        long remainingMillis = entry.expireAtMillis() - nowMillis();
        return remainingMillis <= 0 ? 0 : (remainingMillis + 999) / 1000;
    }

    @Override
    public long delete(String... keys) {
        long deleted = 0;
        for (String key : keys) {
            Entry removed = map().remove(key);
            if (isLive(removed)) {
                deleted++;
            }
        }
        return deleted;
    }

    @Override
    public void hset(String key, String field, String value) {
        map().compute(key, (ignored, entry) -> {
            if (isLive(entry) && entry.value() != null) {
                throw new IllegalStateException("写入哈希失败：键 " + key + " 不是哈希类型");
            }
            Map<String, String> hash = new HashMap<>(isLive(entry) ? entry.hash() : Map.of());
            hash.put(field, value);
            // 与 Redis 一致：HSET 不改变键的过期时间，键不存在时新建且不带过期时间
            long expireAt = isLive(entry) ? entry.expireAtMillis() : NEVER;
            return new Entry(null, Map.copyOf(hash), expireAt);
        });
    }

    @Override
    public Map<String, String> hgetall(String key) {
        Entry entry = liveEntry(key);
        if (entry == null) {
            return Map.of();
        }
        Map<String, String> copy = new LinkedHashMap<>();
        if (entry.hash() != null) {
            copy.putAll(entry.hash());
        }
        return copy;
    }

    @Override
    public long hdel(String key, String... fields) {
        if (fields.length == 0) {
            return 0;
        }
        AtomicLong removed = new AtomicLong();
        map().compute(key, (ignored, entry) -> {
            if (!isLive(entry)) {
                return entry;
            }
            Map<String, String> hash = new HashMap<>(entry.hash());
            for (String field : fields) {
                if (hash.remove(field) != null) {
                    removed.incrementAndGet();
                }
            }
            // 与 Redis 一致：最后一个字段被删除后键随之消失
            return hash.isEmpty() ? null : new Entry(entry.value(), Map.copyOf(hash), entry.expireAtMillis());
        });
        return removed.get();
    }

    /**
     * 当前条目总数，供监控与测试使用。容量淘汰由缓存延后执行，这里先完成待处理的清理再计数，
     * 因此返回值不会超过构造时设置的上限。
     */
    public long estimatedSize() {
        cache.cleanUp();
        return cache.estimatedSize();
    }

    private ConcurrentMap<String, Entry> map() {
        return cache.asMap();
    }

    private Entry liveEntry(String key) {
        Entry entry = cache.getIfPresent(key);
        if (!isLive(entry)) {
            if (entry != null) {
                cache.invalidate(key);
            }
            return null;
        }
        return entry;
    }

    private boolean isLive(Entry entry) {
        return entry != null && !entry.hasExpired(nowMillis());
    }

    private long expireAt(Duration ttl) {
        if (ttl == null) {
            return NEVER;
        }
        return nowMillis() + ttl.toMillis();
    }

    private static long nowMillis() {
        return System.nanoTime() / 1_000_000L;
    }
}
