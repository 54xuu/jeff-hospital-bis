package com.jeff.bis.lab.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.lab.service.LabReportService;
import com.jeff.bis.lab.vo.LabReportSaveRequest;
import com.jeff.bis.lab.vo.LabReportVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 检验报告示例接口。
 */
@RestController
@RequestMapping("/api/lab/report")
public class LabReportController {

    private final LabReportService reportService;

    public LabReportController(LabReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('lab:report:list')")
    public ApiResponse<PageResult<LabReportVO>> page(@RequestParam(required = false) Long hospitalId,
                                                     @RequestParam(required = false) String keyword,
                                                     @RequestParam(defaultValue = "1") long pageNo,
                                                     @RequestParam(defaultValue = "10") long pageSize) {
        return ApiResponse.success(reportService.page(hospitalId, keyword, pageNo, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('lab:report:list')")
    public ApiResponse<LabReportVO> detail(@PathVariable Long id) {
        return ApiResponse.success(reportService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('lab:report:save')")
    public ApiResponse<LabReportVO> create(@Valid @RequestBody LabReportSaveRequest request) {
        return ApiResponse.success(reportService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('lab:report:save')")
    public ApiResponse<LabReportVO> update(@PathVariable Long id,
                                           @Valid @RequestBody LabReportSaveRequest request) {
        return ApiResponse.success(reportService.update(id, request));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('flow:submit')")
    public ApiResponse<LabReportVO> submit(@PathVariable Long id) {
        return ApiResponse.success(reportService.submit(id));
    }
}
