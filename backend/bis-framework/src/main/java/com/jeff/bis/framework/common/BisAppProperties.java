package com.jeff.bis.framework.common;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.regex.Pattern;

/**
 * 应用标识：派生会话 Cookie 名与 Redis 键前缀。
 *
 * <p>同一浏览器域下部署多个系统时 Cookie 名不能相同，同一 Redis 实例下键前缀也不能相同。
 * 复制本底座生成新系统时，只需把 {@code BIS_APP_KEY} 与前端 {@code platform-config.json} 的
 * {@code AppKey} 改成同一个值，两端的命名空间就会一起切换。
 *
 * <p>约定：小写字母开头，2～32 位，只含小写字母、数字、下划线与中划线。
 */
@ConfigurationProperties(prefix = "bis.app")
public class BisAppProperties implements InitializingBean {

    public static final String DEFAULT_KEY = "bis";

    private static final Pattern KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9_-]{1,31}$");

    private String key = DEFAULT_KEY;

    @Override
    public void afterPropertiesSet() {
        String normalized = key == null ? "" : key.trim();
        if (!KEY_PATTERN.matcher(normalized).matches()) {
            throw new IllegalStateException("应用标识不合法（bis.app.key，环境变量 BIS_APP_KEY）：" + key
                    + "。只能使用小写字母开头的 2～32 位小写字母、数字、下划线或中划线");
        }
        key = normalized;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    /**
     * 会话 Cookie 名：{@code <key>_SESSION}。
     */
    public String cookieName() {
        return key + "_SESSION";
    }

    /**
     * Redis 键前缀，形如 {@code bis:}。
     */
    public String redisNamespace() {
        return key + ":";
    }
}
