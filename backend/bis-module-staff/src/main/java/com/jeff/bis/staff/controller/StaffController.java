package com.jeff.bis.staff.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.staff.constant.StaffPermissions;
import com.jeff.bis.staff.service.StaffService;
import com.jeff.bis.staff.vo.StaffPageQuery;
import com.jeff.bis.staff.vo.StaffSaveRequest;
import com.jeff.bis.staff.vo.StaffVO;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 员工档案接口。
 */
@RestController
@RequestMapping("/api/staff")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('" + StaffPermissions.LIST + "')")
    public ApiResponse<PageResult<StaffVO>> page(@Valid StaffPageQuery query) {
        return ApiResponse.success(staffService.page(query));
    }

    /**
     * 员工下拉：用户管理里选员工带出显示名时使用。
     */
    @GetMapping("/options")
    @PreAuthorize("hasAuthority('" + StaffPermissions.LIST + "')")
    public ApiResponse<List<StaffVO>> options(@RequestParam Long hospitalId) {
        return ApiResponse.success(staffService.options(hospitalId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + StaffPermissions.SAVE + "')")
    public ApiResponse<StaffVO> create(@Valid @RequestBody StaffSaveRequest request) {
        return ApiResponse.success(staffService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('" + StaffPermissions.SAVE + "')")
    public ApiResponse<StaffVO> update(@PathVariable Long id, @Valid @RequestBody StaffSaveRequest request) {
        return ApiResponse.success(staffService.update(id, request));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('" + StaffPermissions.SAVE + "')")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        staffService.updateStatus(id, request.status());
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('" + StaffPermissions.DELETE + "')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        staffService.delete(id);
        return ApiResponse.success();
    }
}
