package com.jeff.bis.system.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.system.service.AuthService;
import com.jeff.bis.system.vo.ChangePasswordRequest;
import com.jeff.bis.system.vo.LoginRequest;
import com.jeff.bis.system.vo.UserSnapshotVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。
 *
 * <p>登录失败返回 HTTP 200 + {@code code != 0} + 具体原因，不使用 HTTP 401；
 * {@code /me} 未登录返回 HTTP 401；登出使服务端会话失效。
 */
@RestController
@RequestMapping("/api/system/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<UserSnapshotVO> login(@Valid @RequestBody LoginRequest request,
                                             HttpServletRequest httpRequest,
                                             HttpServletResponse httpResponse) {
        return ApiResponse.success(authService.login(request, httpRequest, httpResponse));
    }

    @GetMapping("/me")
    public ApiResponse<UserSnapshotVO> me() {
        return ApiResponse.success(authService.currentSnapshot());
    }

    /**
     * 修改自己的密码；成功后强制改密标记解除。
     */
    @PostMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return ApiResponse.success();
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest httpRequest) {
        authService.logout(httpRequest);
        return ApiResponse.success();
    }
}
