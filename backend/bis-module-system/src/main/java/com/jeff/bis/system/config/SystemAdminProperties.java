package com.jeff.bis.system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 初始化管理员配置（{@code bis.system.admin.*}），取值来自环境变量
 * {@code BIS_ADMIN_USERNAME} / {@code BIS_ADMIN_PASSWORD}。
 *
 * <p>仓库不提供任何默认口令；未配置时跳过初始化管理员。
 */
@ConfigurationProperties(prefix = "bis.system.admin")
public class SystemAdminProperties {

    /**
     * 初始化管理员用户名。
     */
    private String username;

    /**
     * 初始化管理员口令（明文，仅用于首次创建时生成 BCrypt 哈希，禁止记录日志）。
     */
    private String password;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
