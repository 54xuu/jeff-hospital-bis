package com.jeff.bis.framework.store;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 进程内键值存储单元测试：与 Redis 命令语义保持一致（过期、自增保留 TTL、哈希随最后字段消失）。
 */
class MemoryKeyValueStoreTest {

    private static final Duration SHORT = Duration.ofMillis(150);

    private final MemoryKeyValueStore store = new MemoryKeyValueStore(16);

    @Test
    void stringGetSetWithoutTtl() {
        store.set("k", "v", null);

        assertThat(store.get("k")).isEqualTo("v");
        assertThat(store.getExpireSeconds("k")).isEqualTo(KeyValueStore.NO_EXPIRY);
        assertThat(store.get("missing")).isNull();
        assertThat(store.getExpireSeconds("missing")).isEqualTo(KeyValueStore.KEY_NOT_FOUND);
    }

    @Test
    void stringExpiresAfterTtl() throws InterruptedException {
        store.set("k", "v", SHORT);

        assertThat(store.get("k")).isEqualTo("v");
        assertThat(store.getExpireSeconds("k")).isBetween(0L, 1L);
        Thread.sleep(400);

        assertThat(store.get("k")).isNull();
        assertThat(store.getExpireSeconds("k")).isEqualTo(KeyValueStore.KEY_NOT_FOUND);
    }

    @Test
    void incrementStartsAtOneAndKeepsExpiry() throws InterruptedException {
        assertThat(store.increment("k")).isEqualTo(1L);
        assertThat(store.increment("k")).isEqualTo(2L);
        assertThat(store.expire("k", SHORT)).isTrue();
        assertThat(store.increment("k")).isEqualTo(3L);
        Thread.sleep(400);

        // 键过期后重新从 1 开始
        assertThat(store.increment("k")).isEqualTo(1L);
    }

    @Test
    void expireReturnsFalseWhenKeyMissing() {
        assertThat(store.expire("missing", SHORT)).isFalse();
    }

    @Test
    void deleteCountsOnlyExistingKeys() {
        store.set("a", "1", null);
        store.set("c", "3", null);

        assertThat(store.delete("a", "b", "c")).isEqualTo(2L);
        assertThat(store.get("a")).isNull();
        assertThat(store.get("c")).isNull();
        assertThat(store.delete()).isZero();
    }

    @Test
    void hashOperations() {
        store.hset("h", "f1", "v1");
        store.hset("h", "f2", "v2");

        assertThat(store.hgetall("h")).containsExactlyInAnyOrderEntriesOf(Map.of("f1", "v1", "f2", "v2"));
        assertThat(store.hdel("h", "f1", "fx")).isEqualTo(1L);
        assertThat(store.hgetall("h")).containsExactly(Map.entry("f2", "v2"));
        // 最后一个字段被删除后键随之消失
        assertThat(store.hdel("h", "f2")).isEqualTo(1L);
        assertThat(store.hgetall("h")).isEmpty();
        assertThat(store.get("h")).isNull();
        assertThat(store.hdel("h", "f2")).isZero();
    }

    @Test
    void newHashDoesNotInheritOldEntry() throws InterruptedException {
        store.set("h", "old", SHORT);
        Thread.sleep(400);

        store.hset("h", "f", "v");

        assertThat(store.get("h")).isNull();
        assertThat(store.hgetall("h")).containsExactly(Map.entry("f", "v"));
        assertThat(store.getExpireSeconds("h")).isEqualTo(KeyValueStore.NO_EXPIRY);
    }

    @Test
    void maximumSizeBoundsEntries() {
        MemoryKeyValueStore bounded = new MemoryKeyValueStore(2);
        for (int i = 0; i < 50; i++) {
            bounded.set("k" + i, "v", null);
        }

        assertThat(bounded.estimatedSize()).isLessThanOrEqualTo(2);
    }

    @Test
    void incrementRejectsNonNumericValue() {
        store.set("k", "abc", null);

        assertThatThrownBy(() -> store.increment("k")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void setRejectsNullValue() {
        assertThatThrownBy(() -> store.set("k", null, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void typeMismatchIsRejectedLikeRedis() {
        store.hset("h", "f", "v");
        store.set("s", "1", null);

        // 与 Redis 的 WRONGTYPE 一致：哈希键不能自增，字符串键不能写哈希字段，且原值保持不变
        assertThatThrownBy(() -> store.increment("h")).isInstanceOf(IllegalStateException.class).hasMessageContaining("不是字符串类型");
        assertThatThrownBy(() -> store.hset("s", "f", "v")).isInstanceOf(IllegalStateException.class).hasMessageContaining("不是哈希类型");
        assertThat(store.hgetall("h")).containsExactly(Map.entry("f", "v"));
        assertThat(store.get("s")).isEqualTo("1");
    }

    @Test
    void concurrentIncrementIsAtomic() throws Exception {
        int threads = 8;
        int perThread = 250;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int j = 0; j < perThread; j++) {
                        store.increment("counter");
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(store.get("counter")).isEqualTo(String.valueOf(threads * perThread));
    }

    @Test
    void setReplacesHashAndKeepsNoTtl() {
        store.hset("h", "f", "v");
        store.set("h", "plain", Duration.ofSeconds(30));

        assertThat(store.hgetall("h")).isEmpty();
        assertThat(store.get("h")).isEqualTo("plain");
        assertThat(store.getExpireSeconds("h")).isBetween(0L, 30L);
    }
}
