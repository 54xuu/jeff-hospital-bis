package com.jeff.bis.hospital.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.hospital.service.HospitalOrgService;
import com.jeff.bis.hospital.service.HospitalService;
import com.jeff.bis.hospital.storage.HospitalLogoStorage;
import com.jeff.bis.hospital.storage.OrgLogoStorage;
import com.jeff.bis.hospital.vo.HospitalBrandingVO;
import com.jeff.bis.hospital.vo.HospitalPublicVO;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 登录前匿名接口。
 *
 * <p>只暴露排序第一的启用医院名称与 Logo（登录页品牌），以及两个 Logo 图片读取接口；
 * 院区列表在登录后按用户归属返回，不再匿名提供。
 */
@RestController
@RequestMapping("/api/public")
public class PublicBrandingController {

    private final HospitalOrgService orgService;
    private final HospitalService hospitalService;
    private final OrgLogoStorage orgLogoStorage;
    private final HospitalLogoStorage campusLogoStorage;

    public PublicBrandingController(HospitalOrgService orgService,
                                    HospitalService hospitalService,
                                    OrgLogoStorage orgLogoStorage,
                                    HospitalLogoStorage campusLogoStorage) {
        this.orgService = orgService;
        this.hospitalService = hospitalService;
        this.orgLogoStorage = orgLogoStorage;
        this.campusLogoStorage = campusLogoStorage;
    }

    @GetMapping("/branding")
    public ApiResponse<HospitalBrandingVO> branding() {
        return ApiResponse.success(orgService.branding());
    }

    /**
     * 兼容旧版：院区候选列表（仅返回 ID、名称与院区 Logo）。
     */
    @GetMapping("/hospitals")
    public ApiResponse<List<HospitalPublicVO>> hospitals() {
        return ApiResponse.success(hospitalService.listEnabledForLogin());
    }

    /**
     * 读取医院（顶层）Logo；文件不存在返回 404。
     */
    @GetMapping("/org-logo/{id}")
    public ResponseEntity<byte[]> orgLogo(@PathVariable Long id) {
        OrgLogoStorage.LogoFile logo = orgLogoStorage.load(id);
        if (logo == null) {
            return ResponseEntity.notFound().build();
        }
        return image(logo.content(), logo.contentType(), logo.lastModified());
    }

    /**
     * 读取院区 Logo（历史数据）；文件不存在返回 404。
     */
    @GetMapping("/hospital-logo/{id}")
    public ResponseEntity<byte[]> campusLogo(@PathVariable Long id) {
        HospitalLogoStorage.LogoFile logo = campusLogoStorage.load(id);
        if (logo == null) {
            return ResponseEntity.notFound().build();
        }
        return image(logo.content(), logo.contentType(), logo.lastModified());
    }

    private static ResponseEntity<byte[]> image(byte[] content, String contentType, Instant lastModified) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .lastModified(lastModified)
                .body(content);
    }
}
