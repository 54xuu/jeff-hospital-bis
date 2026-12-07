package com.jeff.bis.hospital.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.hospital.service.HospitalService;
import com.jeff.bis.hospital.storage.HospitalLogoStorage;
import com.jeff.bis.hospital.vo.HospitalPublicVO;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/**
 * 登录前匿名接口。
 *
 * <p>只暴露启用院区的 ID、名称与 Logo，供登录页院区下拉与品牌展示使用；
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

    @GetMapping("/hospitals")
    public ApiResponse<List<HospitalPublicVO>> hospitals() {
        return ApiResponse.success(hospitalService.listEnabledForLogin());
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
