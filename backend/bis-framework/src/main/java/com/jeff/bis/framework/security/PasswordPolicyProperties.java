package com.jeff.bis.framework.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 密码策略配置（{@code bis.security.password.*}）。
 *
 * <p>默认值面向医院内网系统：至少 8 位、含大小写字母与数字、90 天过期、不得重复最近 5 次、
 * 管理员重置后强制修改。所有项都可用环境变量覆盖，改小上限前先评估合规要求。
 */
@ConfigurationProperties(prefix = "bis.security.password")
public class PasswordPolicyProperties {

    /** 最小长度 */
    private int minLength = 8;

    /** 最大长度（BCrypt 只处理前 72 字节，超过按 64 位限制） */
    private int maxLength = 64;

    /** 是否要求包含大写字母 */
    private boolean requireUppercase = true;

    /** 是否要求包含小写字母 */
    private boolean requireLowercase = true;

    /** 是否要求包含数字 */
    private boolean requireDigit = true;

    /** 是否要求包含符号 */
    private boolean requireSymbol = false;

    /** 密码有效期（天），0 表示不过期 */
    private int maxAgeDays = 90;

    /** 不得与最近多少次的历史密码相同，0 表示不限制 */
    private int historyCount = 5;

    /** 管理员重置密码后是否强制用户下次登录修改 */
    private boolean forceChangeAfterReset = true;

    /**
     * 密码有效期；不过期时返回 {@code null}。
     */
    public Duration maxAge() {
        return maxAgeDays <= 0 ? null : Duration.ofDays(maxAgeDays);
    }

    public int getMinLength() {
        return minLength;
    }

    public void setMinLength(int minLength) {
        this.minLength = minLength;
    }

    public int getMaxLength() {
        return maxLength;
    }

    public void setMaxLength(int maxLength) {
        this.maxLength = maxLength;
    }

    public boolean isRequireUppercase() {
        return requireUppercase;
    }

    public void setRequireUppercase(boolean requireUppercase) {
        this.requireUppercase = requireUppercase;
    }

    public boolean isRequireLowercase() {
        return requireLowercase;
    }

    public void setRequireLowercase(boolean requireLowercase) {
        this.requireLowercase = requireLowercase;
    }

    public boolean isRequireDigit() {
        return requireDigit;
    }

    public void setRequireDigit(boolean requireDigit) {
        this.requireDigit = requireDigit;
    }

    public boolean isRequireSymbol() {
        return requireSymbol;
    }

    public void setRequireSymbol(boolean requireSymbol) {
        this.requireSymbol = requireSymbol;
    }

    public int getMaxAgeDays() {
        return maxAgeDays;
    }

    public void setMaxAgeDays(int maxAgeDays) {
        this.maxAgeDays = maxAgeDays;
    }

    public int getHistoryCount() {
        return historyCount;
    }

    public void setHistoryCount(int historyCount) {
        this.historyCount = historyCount;
    }

    public boolean isForceChangeAfterReset() {
        return forceChangeAfterReset;
    }

    public void setForceChangeAfterReset(boolean forceChangeAfterReset) {
        this.forceChangeAfterReset = forceChangeAfterReset;
    }
}
