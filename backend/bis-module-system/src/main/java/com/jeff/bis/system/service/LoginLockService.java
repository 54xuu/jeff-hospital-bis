package com.jeff.bis.system.service;

/**
 * 登录失败锁定：失败计数与锁定状态存放在键值存储（Redis 或进程内存，由 {@code BIS_STORE_TYPE} 决定）。
 */
public interface LoginLockService {

    /**
     * 剩余锁定秒数；未锁定返回 0。
     */
    long remainingLockSeconds(String username);

    /**
     * 记录一次登录失败；连续失败达到配置次数（{@code bis.security.login.max-fail-attempts}）即锁定
     * {@code bis.security.login.lock-minutes} 分钟。
     */
    void recordFailure(String username);

    /**
     * 清除失败计数与锁定状态（登录成功、管理员重置口令时调用）。
     */
    void clear(String username);
}
