package com.jeff.bis.dept.controller;

import com.jeff.bis.dept.constant.DeptPermissions;
import com.jeff.bis.dept.service.DeptService;
import com.jeff.bis.dept.vo.DeptSaveRequest;
import com.jeff.bis.dept.vo.DeptTreeQuery;
import com.jeff.bis.dept.vo.DeptVO;
import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.system.vo.StatusRequest;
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
 * 科室管理接口。服务端以权限码校验作为唯一安全边界，医院数据范围在 Service 层按授权医院隔离。
 */
@RestController
@RequestMapping("/api/dept")
public class DeptController {

    private final DeptService deptService;

    public DeptController(DeptService deptService) {
        this.deptService = deptService;
    }

    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('" + DeptPermissions.LIST + "')")
    public ApiResponse<List<DeptVO>> tree(@Valid DeptTreeQuery query) {
        return ApiResponse.success(deptService.tree(query));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + DeptPermissions.SAVE + "')")
    public ApiResponse<DeptVO> create(@Valid @RequestBody DeptSaveRequest request) {
        return ApiResponse.success(deptService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('" + DeptPermissions.SAVE + "')")
    public ApiResponse<DeptVO> update(@PathVariable Long id, @Valid @RequestBody DeptSaveRequest request) {
        return ApiResponse.success(deptService.update(id, request));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('" + DeptPermissions.SAVE + "')")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        deptService.updateStatus(id, request.status());
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('" + DeptPermissions.DELETE + "')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        deptService.delete(id);
        return ApiResponse.success();
    }
}
