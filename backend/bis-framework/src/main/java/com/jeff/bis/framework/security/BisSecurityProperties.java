package com.jeff.bis.framework.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 安全骨架配置（{@code bis.security.*}）。
 *
 * <p>默认只放行健康检查，其余请求一律要求已认证；登录接口、RBAC、锁定策略由后续任务扩展。
 */
@ConfigurationProperties(prefix = "bis.security")
public class BisSecurityProperties {

    /**
     * 免认证路径（Ant 风格）。默认仅健康检查。
     */
    private List<String> permitPaths = new ArrayList<>(List.of(
            "/api/health",
            "/api/health/**",
            "/actuator/health",
            "/actuator/health/**"));

    /**
     * 是否启用 CSRF 防护。默认关闭：会话 Cookie 使用 SameSite=Lax，已阻断跨站携带；
     * 若后续改为 SameSite=None，请同时开启本开关。
     */
    private boolean csrfEnabled = false;

    /**
     * 登录失败锁定策略。
     */
    private Login login = new Login();

    public List<String> getPermitPaths() {
        return permitPaths;
    }

    public void setPermitPaths(List<String> permitPaths) {
        this.permitPaths = permitPaths;
    }

    public boolean isCsrfEnabled() {
        return csrfEnabled;
    }

    public void setCsrfEnabled(boolean csrfEnabled) {
        this.csrfEnabled = csrfEnabled;
    }

    public Login getLogin() {
        return login;
    }

    public void setLogin(Login login) {
        this.login = login;
    }

    /**
     * 登录失败锁定：连续失败达到 {@code maxFailAttempts} 次即锁定 {@code lockMinutes} 分钟，
     * 计数与锁定状态存 Redis；锁定期间即使口令正确也拒绝登录。
     */
    public static class Login {

        /**
         * 允许的连续失败次数，达到即锁定。
         */
        private int maxFailAttempts = 5;

        /**
         * 同一 IP 允许的连续失败次数（跨用户名），达到即锁定该 IP。
         */
        private int maxIpFailAttempts = 20;

        /**
         * 锁定时长（分钟），同时作为失败计数的有效窗口。
         */
        private int lockMinutes = 15;

        public int getMaxFailAttempts() {
            return maxFailAttempts;
        }

        public void setMaxFailAttempts(int maxFailAttempts) {
            this.maxFailAttempts = maxFailAttempts;
        }

        public int getLockMinutes() {
            return lockMinutes;
        }

        public int getMaxIpFailAttempts() {
            return maxIpFailAttempts;
        }

        public void setMaxIpFailAttempts(int maxIpFailAttempts) {
            this.maxIpFailAttempts = maxIpFailAttempts;
        }

        public void setLockMinutes(int lockMinutes) {
            this.lockMinutes = lockMinutes;
        }
    }
}
