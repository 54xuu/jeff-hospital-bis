package com.jeff.bis.system.service;

import com.jeff.bis.system.vo.LoginRequest;
import com.jeff.bis.system.vo.UserSnapshotVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 认证：登录、当前用户与登出。
 */
public interface AuthService {

    /**
     * 登录并建立 Redis 会话（Cookie 名为 {@code <应用标识>_SESSION}，应用标识见 BisAppProperties）。
     *
     * <p>失败一律抛出业务异常（HTTP 200 + {@code code != 0} + 具体原因），不使用 HTTP 401，
     * 便于前端展示「用户名或密码错误」「账号已停用」「账号锁定 N 分钟」。
     *
     * @throws com.jeff.bis.framework.common.BizException 登录失败（HTTP 200，业务码非 0）
     */
    UserSnapshotVO login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse);

    /**
     * 当前登录用户快照；未登录抛出 401。
     */
    UserSnapshotVO currentSnapshot();

    /**
     * 登出：使服务端会话失效。
     */
    void logout(HttpServletRequest httpRequest);
}
