package com.jeff.bis.patient.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.patient.constant.PatientPermissions;
import com.jeff.bis.patient.service.PatientService;
import com.jeff.bis.patient.vo.PatientPageQuery;
import com.jeff.bis.patient.vo.PatientSaveRequest;
import com.jeff.bis.patient.vo.PatientVO;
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
 * 患者管理接口。服务端以权限码校验作为唯一安全边界，医院数据范围在 Service 层按授权医院隔离。
 */
@RestController
@RequestMapping("/api/patient")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    /**
     * 分页列表：敏感字段脱敏。
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('" + PatientPermissions.LIST + "')")
    public ApiResponse<PageResult<PatientVO>> page(@Valid PatientPageQuery query) {
        return ApiResponse.success(patientService.page(query));
    }

    /**
     * 患者详情：返回完整敏感字段，需 {@code patient:detail} 权限。
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('" + PatientPermissions.DETAIL + "')")
    public ApiResponse<PatientVO> detail(@PathVariable Long id) {
        return ApiResponse.success(patientService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + PatientPermissions.SAVE + "')")
    public ApiResponse<PatientVO> create(@Valid @RequestBody PatientSaveRequest request) {
        return ApiResponse.success(patientService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('" + PatientPermissions.SAVE + "')")
    public ApiResponse<PatientVO> update(@PathVariable Long id, @Valid @RequestBody PatientSaveRequest request) {
        return ApiResponse.success(patientService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('" + PatientPermissions.DELETE + "')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        patientService.delete(id);
        return ApiResponse.success();
    }
}
