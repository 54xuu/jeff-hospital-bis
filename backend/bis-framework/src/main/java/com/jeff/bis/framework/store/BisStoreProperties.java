package com.jeff.bis.framework.store;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Locale;

/**
 * 存储类型选择：{@code redis}（默认）或 {@code memory}。
 *
 * <p>{@code BIS_STORE_TYPE=redis}：会话、登录锁定、缓存与在线会话登记存 Redis，支持多实例部署与重启不丢会话。
 *
 * <p>{@code BIS_STORE_TYPE=memory}：以上数据保存在后端进程内存中，只需要 JDK 与达梦即可运行；
 * 仅适用于单实例部署，后端重启后用户需要重新登录，登录失败计数也随进程重置。
 * 不需要配置 Redis 的任何连接参数与口令。
 */
@ConfigurationProperties(prefix = "bis.store")
public class BisStoreProperties implements InitializingBean {

    public static final String REDIS = "redis";
    public static final String MEMORY = "memory";

    /** 单个内存仓库最多保留的条目数，防止无界增长 */
    private long maxEntries = 100_000;

    private String type = REDIS;

    @Override
    public void afterPropertiesSet() {
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if (!REDIS.equals(normalized) && !MEMORY.equals(normalized)) {
            throw new IllegalStateException("存储类型不合法（bis.store.type，环境变量 BIS_STORE_TYPE）：" + type
                    + "。只能使用 redis 或 memory");
        }
        type = normalized;
        if (maxEntries < 1) {
            throw new IllegalStateException("bis.store.max-entries 必须大于 0，当前值：" + maxEntries);
        }
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isRedis() {
        return REDIS.equals(type);
    }

    public boolean isMemory() {
        return MEMORY.equals(type);
    }

    public long getMaxEntries() {
        return maxEntries;
    }

    public void setMaxEntries(long maxEntries) {
        this.maxEntries = maxEntries;
    }
}
