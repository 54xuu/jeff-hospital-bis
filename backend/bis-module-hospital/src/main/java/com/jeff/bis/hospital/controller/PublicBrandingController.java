package com.jeff.bis.hospital.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.hospital.service.HospitalService;
import com.jeff.bis.hospital.storage.HospitalLogoStorage;
import com.jeff.bis.hospital.vo.HospitalBrandingVO;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * 登录前匿名品牌接口。
 *
 * <p>只暴露默认医院（排序第一的启用医院）的名称与 Logo，用于登录页品牌展示；
 * 不返回其它医院数据，也不返回任何业务信息。
 */
@RestController
@RequestMapping("/api/public")
public class PublicBrandingController {

    private final HospitalService hospitalService;
    private final HospitalLogoStorage logoStorage;

    public PublicBrandingController(HospitalService hospitalService,
                                    HospitalLogoStorage logoStorage) {
        this.hospitalService = hospitalService;
        this.logoStorage = logoStorage;
    }

    @GetMapping("/branding")
    public ApiResponse<HospitalBrandingVO> branding() {
        return ApiResponse.success(hospitalService.branding());
    }

    /**
     * 读取上传的医院 Logo；文件不存在返回 404。
     */
    @GetMapping("/hospital-logo/{id}")
    public ResponseEntity<byte[]> logo(@PathVariable Long id) {
        HospitalLogoStorage.LogoFile logo = logoStorage.load(id);
        if (logo == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(logo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .lastModified(logo.lastModified())
                .body(logo.content());
    }
}
