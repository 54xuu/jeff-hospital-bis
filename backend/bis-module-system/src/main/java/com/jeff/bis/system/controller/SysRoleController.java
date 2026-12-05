package com.jeff.bis.system.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.system.service.SysRoleService;
import com.jeff.bis.system.vo.GrantableVO;
import com.jeff.bis.system.vo.SysRoleSaveRequest;
import com.jeff.bis.system.vo.SysRoleVO;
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

import java.util.List;

/**
 * 角色管理接口。
 */
@RestController
@RequestMapping("/api/system/role")
public class SysRoleController {

    private final SysRoleService sysRoleService;

    public SysRoleController(SysRoleService sysRoleService) {
        this.sysRoleService = sysRoleService;
    }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('system:role:list')")
    public ApiResponse<List<SysRoleVO>> list() {
        return ApiResponse.success(sysRoleService.list());
    }

    /**
     * 当前用户可授予的角色与权限码。登录即可访问：只返回不超过自身权限的部分，
     * 供角色页（权限码勾选）与用户页（角色下拉）过滤可选项。
     */
    @GetMapping("/grantable")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<GrantableVO> grantable() {
        return ApiResponse.success(sysRoleService.grantable());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:role:save')")
    public ApiResponse<SysRoleVO> create(@Valid @RequestBody SysRoleSaveRequest request) {
        return ApiResponse.success(sysRoleService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:save')")
    public ApiResponse<SysRoleVO> update(@PathVariable Long id, @Valid @RequestBody SysRoleSaveRequest request) {
        return ApiResponse.success(sysRoleService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:delete')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        sysRoleService.delete(id);
        return ApiResponse.success();
    }
}
