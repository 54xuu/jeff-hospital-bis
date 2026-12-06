package com.jeff.bis.hospital.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.hospital.constant.HospitalPermissions;
import com.jeff.bis.hospital.service.HospitalService;
import com.jeff.bis.hospital.vo.HospitalPageQuery;
import com.jeff.bis.hospital.vo.HospitalSaveRequest;
import com.jeff.bis.hospital.vo.HospitalVO;
import com.jeff.bis.system.vo.StatusRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 医院管理接口。服务端以权限码校验作为唯一安全边界，医院数据范围在 Service 层按授权医院隔离。
 */
@RestController
@RequestMapping("/api/hospital")
public class HospitalController {

    private final HospitalService hospitalService;

    public HospitalController(HospitalService hospitalService) {
        this.hospitalService = hospitalService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.LIST + "')")
    public ApiResponse<PageResult<HospitalVO>> page(@Valid HospitalPageQuery query) {
        return ApiResponse.success(hospitalService.page(query));
    }

    /**
     * 医院下拉列表：只返回当前用户可见的启用医院。
     */
    @GetMapping("/list")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.LIST + "')")
    public ApiResponse<List<HospitalVO>> list() {
        return ApiResponse.success(hospitalService.listEnabled());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<HospitalVO> create(@Valid @RequestBody HospitalSaveRequest request) {
        return ApiResponse.success(hospitalService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<HospitalVO> update(@PathVariable Long id, @Valid @RequestBody HospitalSaveRequest request) {
        return ApiResponse.success(hospitalService.update(id, request));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        hospitalService.updateStatus(id, request.status());
        return ApiResponse.success();
    }

    /**
     * 上传医院 Logo（PNG/JPG/WEBP，≤2MB），返回更新后的医院。
     */
    @PostMapping(value = "/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<HospitalVO> uploadLogo(@PathVariable Long id,
                                              @RequestParam("file") MultipartFile file) {
        return ApiResponse.success(hospitalService.updateLogo(id, file));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.DELETE + "')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        hospitalService.delete(id);
        return ApiResponse.success();
    }
}
