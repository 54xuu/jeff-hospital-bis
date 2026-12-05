package com.jeff.bis.system.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.entity.SysJobDO;
import com.jeff.bis.system.entity.SysJobLogDO;
import com.jeff.bis.system.job.JobService;
import com.jeff.bis.system.vo.StatusRequest;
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

import java.util.List;

/**
 * 定时任务接口。
 */
@RestController
@RequestMapping("/api/system/job")
public class SysJobController {

    private final JobService jobService;

    public SysJobController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('system:job:list')")
    public ApiResponse<List<SysJobDO>> list() {
        return ApiResponse.success(jobService.list());
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('system:job:save')")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        jobService.updateStatus(id, request.status());
        return ApiResponse.success();
    }

    @PostMapping("/{code}/run")
    @PreAuthorize("hasAuthority('system:job:run')")
    public ApiResponse<SysJobLogDO> run(@PathVariable String code) {
        return ApiResponse.success(jobService.runNow(code));
    }

    @GetMapping("/log/page")
    @PreAuthorize("hasAuthority('system:job:list')")
    public ApiResponse<PageResult<SysJobLogDO>> logs(@RequestParam(required = false) String jobCode,
                                                     @RequestParam(defaultValue = "1") long pageNo,
                                                     @RequestParam(defaultValue = "10") long pageSize) {
        return ApiResponse.success(jobService.logs(jobCode, pageNo, pageSize));
    }
}
