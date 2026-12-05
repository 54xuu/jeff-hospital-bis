package com.jeff.bis.framework.migration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 受控迁移器配置（{@code bis.migration.*}）。
 *
 * <p>迁移使用独立数据源与独立账号（默认 {@code BIS_MIG}），与应用运行账号（默认 {@code BIS_APP}）权限分离。
 * 口令只从环境变量注入，仓库不提供默认值。
 */
@ConfigurationProperties(prefix = "bis.migration")
public class BisMigrationProperties {

    /**
     * 是否启用迁移。默认启用；生产环境可在完成迁移后关闭（关闭时启动自检会校验所有脚本均已执行）。
     */
    private boolean enabled = true;

    /**
     * 迁移数据源 JDBC URL（达梦：{@code jdbc:dm://host:port?schema=模式}）。
     */
    private String url;

    /**
     * 迁移账号。
     */
    private String username;

    /**
     * 迁移账号口令（环境变量注入，无默认值）。
     */
    private String password;

    /**
     * 脚本位置（Ant 风格），默认扫描 classpath 下所有模块的达梦脚本。
     */
    private String location = "classpath*:db/migration/dm/V*__*.sql";

    /**
     * 应用运行账号：迁移完成后把业务模式下表的 DML 权限授予该账号。留空则不授权。
     */
    private String grantTo;

    /**
     * 已执行脚本的校验和与当前脚本不一致时是否中止启动。默认中止：已执行的迁移脚本不得修改，只能新增版本。
     * 设为 {@code false} 时只告警并跳过该版本，仅用于确认过差异后的临时处置。
     */
    private boolean failOnChecksumMismatch = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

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

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getGrantTo() {
        return grantTo;
    }

    public void setGrantTo(String grantTo) {
        this.grantTo = grantTo;
    }

    public boolean isFailOnChecksumMismatch() {
        return failOnChecksumMismatch;
    }

    public void setFailOnChecksumMismatch(boolean failOnChecksumMismatch) {
        this.failOnChecksumMismatch = failOnChecksumMismatch;
    }
}
