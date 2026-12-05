package com.jeff.bis.system.controller;

import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.system.service.AuthService;
import com.jeff.bis.system.vo.ProfileVO;
import com.jeff.bis.system.vo.UpdateProfileRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人中心：查看与修改自己的资料（任何已登录用户可用，不需要额外权限码）。
 */
@RestController
@RequestMapping("/api/system/profile")
public class ProfileController {

    private final AuthService authService;

    public ProfileController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ApiResponse<ProfileVO> profile() {
        return ApiResponse.success(authService.profile());
    }

    @PutMapping
    @BisAudit(action = "profile:update", targetType = "user")
    public ApiResponse<ProfileVO> update(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.success(authService.updateProfile(request));
    }
}
