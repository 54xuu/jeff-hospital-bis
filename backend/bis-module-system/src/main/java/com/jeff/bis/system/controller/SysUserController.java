package com.jeff.bis.system.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.service.SysUserService;
import com.jeff.bis.system.vo.PasswordResetRequest;
import com.jeff.bis.system.vo.StatusRequest;
import com.jeff.bis.system.vo.SysUserPageQuery;
import com.jeff.bis.system.vo.SysUserSaveRequest;
import com.jeff.bis.system.vo.SysUserVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户管理接口。服务端以权限码校验作为唯一安全边界。
 */
@RestController
@RequestMapping("/api/system/user")
public class SysUserController {

    private final SysUserService sysUserService;

    public SysUserController(SysUserService sysUserService) {
        this.sysUserService = sysUserService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('system:user:list')")
    public ApiResponse<PageResult<SysUserVO>> page(@Valid SysUserPageQuery query) {
        return ApiResponse.success(sysUserService.page(query));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:user:save')")
    public ApiResponse<SysUserVO> create(@Valid @RequestBody SysUserSaveRequest request) {
        return ApiResponse.success(sysUserService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:save')")
    public ApiResponse<SysUserVO> update(@PathVariable Long id, @Valid @RequestBody SysUserSaveRequest request) {
        return ApiResponse.success(sysUserService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:delete')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        sysUserService.delete(id);
        return ApiResponse.success();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('system:user:save')")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        sysUserService.updateStatus(id, request.status());
        return ApiResponse.success();
    }

    @PutMapping("/{id}/password")
    @PreAuthorize("hasAuthority('system:user:save')")
    public ApiResponse<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetRequest request) {
        sysUserService.resetPassword(id, request.password());
        return ApiResponse.success();
    }
}
