package com.jeff.bis.hospital.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.hospital.constant.HospitalPermissions;
import com.jeff.bis.hospital.service.HospitalOrgService;
import com.jeff.bis.hospital.vo.HospitalOrgSaveRequest;
import com.jeff.bis.hospital.vo.HospitalOrgVO;
import com.jeff.bis.hospital.vo.OrgTreeVO;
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
 * 组织机构接口：医院 → 院区 → 科室三级树与医院自身维护。
 *
 * <p>院区沿用 {@code /api/hospital}，科室沿用 {@code /api/dept}；本控制器只提供树与医院层级。
 */
@RestController
@RequestMapping("/api/org")
public class OrgController {

    private final HospitalOrgService orgService;

    public OrgController(HospitalOrgService orgService) {
        this.orgService = orgService;
    }

    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.LIST + "')")
    public ApiResponse<List<OrgTreeVO>> tree() {
        return ApiResponse.success(orgService.tree());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.LIST + "')")
    public ApiResponse<HospitalOrgVO> detail(@PathVariable Long id) {
        return ApiResponse.success(orgService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<HospitalOrgVO> create(@Valid @RequestBody HospitalOrgSaveRequest request) {
        return ApiResponse.success(orgService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<HospitalOrgVO> update(@PathVariable Long id,
                                             @Valid @RequestBody HospitalOrgSaveRequest request) {
        return ApiResponse.success(orgService.update(id, request));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        orgService.updateStatus(id, request.status());
        return ApiResponse.success();
    }

    @PostMapping(value = "/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('" + HospitalPermissions.SAVE + "')")
    public ApiResponse<HospitalOrgVO> uploadLogo(@PathVariable Long id,
                                                 @RequestParam("file") MultipartFile file) {
        return ApiResponse.success(orgService.updateLogo(id, file));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('" + HospitalPermissions.DELETE + "')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        orgService.delete(id);
        return ApiResponse.success();
    }
}
