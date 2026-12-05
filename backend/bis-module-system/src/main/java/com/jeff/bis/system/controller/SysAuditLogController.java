package com.jeff.bis.system.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.vo.AuditLogPageQuery;
import com.jeff.bis.system.vo.AuditLogVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审计日志查询接口。只提供查询，不提供修改与删除。
 */
@RestController
@RequestMapping("/api/system/audit")
public class SysAuditLogController {

    private final AuditLogService auditLogService;

    public SysAuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('system:audit:list')")
    public ApiResponse<PageResult<AuditLogVO>> page(@Valid AuditLogPageQuery query) {
        return ApiResponse.success(auditLogService.page(query));
    }
}
