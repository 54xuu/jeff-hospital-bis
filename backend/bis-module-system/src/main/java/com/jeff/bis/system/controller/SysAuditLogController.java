package com.jeff.bis.system.controller;

import cn.idev.excel.FastExcel;
import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.vo.AuditLogPageQuery;
import com.jeff.bis.system.vo.AuditExportRow;
import com.jeff.bis.system.vo.AuditLogVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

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

    /** 导出上限：避免一次导出把内存与响应打满 */
    private static final int EXPORT_LIMIT = 10_000;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('system:audit:list')")
    public ApiResponse<PageResult<AuditLogVO>> page(@Valid AuditLogPageQuery query) {
        return ApiResponse.success(auditLogService.page(query));
    }

    /**
     * 导出审计日志（Excel）。筛选条件与分页接口一致，最多导出 {@value #EXPORT_LIMIT} 条。
     */
    @GetMapping("/export")
    @PreAuthorize("hasAuthority('system:audit:export')")
    public void export(@Valid AuditLogPageQuery query, HttpServletResponse response) throws IOException {
        query.setPageNo(1);
        query.setPageSize(EXPORT_LIMIT);
        List<AuditExportRow> rows = auditLogService.page(query).getList().stream()
                .map(SysAuditLogController::toRow)
                .toList();
        String fileName = URLEncoder.encode("审计日志.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + fileName);
        FastExcel.write(response.getOutputStream(), AuditExportRow.class)
                .sheet("审计日志")
                .doWrite(rows);
    }

    private static AuditExportRow toRow(AuditLogVO vo) {
        AuditExportRow row = new AuditExportRow();
        row.setCreateTime(vo.createTime() == null ? null : vo.createTime().format(TIME_FORMATTER));
        row.setOperator(vo.operator());
        row.setAction(vo.action());
        row.setTarget(vo.target());
        row.setResult(vo.result());
        row.setClientIp(vo.clientIp());
        row.setDurationMs(vo.durationMs());
        row.setDetail(vo.detail());
        return row;
    }
}
