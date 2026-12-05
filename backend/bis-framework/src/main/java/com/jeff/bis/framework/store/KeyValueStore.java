package com.jeff.bis.framework.store;

import java.time.Duration;
import java.util.Map;

/**
 * 键值存储抽象：登录失败锁定、在线会话登记等小状态统一存在这里，
 * 由 {@code BIS_STORE_TYPE} 决定落在 Redis 还是进程内存，业务代码只面向本接口。
 *
 * <p>语义与 Redis 对应命令保持一致：
 * <ul>
 *   <li>键不存在与键已过期视为同一种情况（读取返回 {@code null} 或空集合）；</li>
 *   <li>{@link #increment(String)} 在键已有过期时间时保持过期时间不变；</li>
 *   <li>哈希的最后一个字段被删除后，哈希键随之消失。</li>
 * </ul>
 * 键名应带应用命名空间前缀（见 {@link com.jeff.bis.framework.common.BisAppProperties}），本接口不做前缀处理。
 */
public interface KeyValueStore {

    /** 键不存在 */
    long KEY_NOT_FOUND = -2;

    /** 键存在但永不过期 */
    long NO_EXPIRY = -1;

    /**
     * 读取字符串值；键不存在或已过期返回 {@code null}。
     */
    String get(String key);

    /**
     * 写入字符串值；{@code ttl} 为 {@code null} 表示永不过期。
     */
    void set(String key, String value, Duration ttl);

    /**
     * 自增并返回自增后的值；键不存在时从 1 开始。
     */
    long increment(String key);

    /**
     * 为已存在的键重新设置过期时间；键不存在返回 {@code false}。
     */
    boolean expire(String key, Duration ttl);

    /**
     * 剩余过期秒数：{@link #KEY_NOT_FOUND} 表示键不存在，{@link #NO_EXPIRY} 表示永不过期。
     */
    long getExpireSeconds(String key);

    /**
     * 删除键，返回实际删除的键数。
     */
    long delete(String... keys);

    /**
     * 写入哈希的一个字段；哈希键不存在时创建（不带过期时间）。
     */
    void hset(String key, String field, String value);

    /**
     * 读取整个哈希；键不存在或已过期返回空 Map。
     */
    Map<String, String> hgetall(String key);

    /**
     * 删除哈希的若干字段，返回实际删除的字段数。
     */
    long hdel(String key, String... fields);
}
