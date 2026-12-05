package com.jeff.bis.flow.controller;

import com.jeff.bis.flow.service.FlowService;
import com.jeff.bis.flow.vo.FlowActionRequest;
import com.jeff.bis.flow.vo.FlowInstanceVO;
import com.jeff.bis.flow.vo.FlowSubmitRequest;
import com.jeff.bis.flow.vo.FlowTaskVO;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 流程中心接口：提交、审核、撤回与待办/已办/我发起的。
 */
@RestController
@RequestMapping("/api/flow")
public class FlowController {

    private final FlowService flowService;

    public FlowController(FlowService flowService) {
        this.flowService = flowService;
    }

    @PostMapping("/submit")
    @PreAuthorize("hasAuthority('flow:submit')")
    @BisAudit(action = "flow:submit", targetType = "flow", targetId = "#request.bizId()")
    public ApiResponse<FlowInstanceVO> submit(@Valid @RequestBody FlowSubmitRequest request) {
        return ApiResponse.success(flowService.submit(request));
    }

    @PostMapping("/approve")
    @PreAuthorize("hasAuthority('flow:approve')")
    @BisAudit(action = "flow:approve", targetType = "flow_task", targetId = "#request.taskId()")
    public ApiResponse<FlowInstanceVO> approve(@Valid @RequestBody FlowActionRequest request) {
        return ApiResponse.success(flowService.approve(requireTaskId(request), request.comment()));
    }

    @PostMapping("/batch-approve")
    @PreAuthorize("hasAuthority('flow:approve')")
    @BisAudit(action = "flow:batch-approve", targetType = "flow_task")
    public ApiResponse<List<String>> batchApprove(@Valid @RequestBody FlowActionRequest request) {
        if (request.taskIds() == null || request.taskIds().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择要审核的任务");
        }
        return ApiResponse.success(flowService.batchApprove(request.taskIds(), request.comment()));
    }

    @PostMapping("/reject")
    @PreAuthorize("hasAuthority('flow:approve')")
    @BisAudit(action = "flow:reject", targetType = "flow_task", targetId = "#request.taskId()")
    public ApiResponse<FlowInstanceVO> reject(@Valid @RequestBody FlowActionRequest request) {
        return ApiResponse.success(flowService.reject(requireTaskId(request), request.comment()));
    }

    @PostMapping("/{instanceId}/withdraw")
    @PreAuthorize("hasAuthority('flow:submit')")
    @BisAudit(action = "flow:withdraw", targetType = "flow", targetId = "#instanceId")
    public ApiResponse<FlowInstanceVO> withdraw(@PathVariable Long instanceId) {
        return ApiResponse.success(flowService.withdraw(instanceId));
    }

    @GetMapping("/todo")
    @PreAuthorize("hasAuthority('flow:todo:list')")
    public ApiResponse<PageResult<FlowTaskVO>> todo(@RequestParam(defaultValue = "1") long pageNo,
                                                    @RequestParam(defaultValue = "10") long pageSize) {
        return ApiResponse.success(flowService.todo(pageNo, pageSize));
    }

    @GetMapping("/done")
    @PreAuthorize("hasAuthority('flow:todo:list')")
    public ApiResponse<PageResult<FlowTaskVO>> done(@RequestParam(defaultValue = "1") long pageNo,
                                                    @RequestParam(defaultValue = "10") long pageSize) {
        return ApiResponse.success(flowService.done(pageNo, pageSize));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('flow:todo:list')")
    public ApiResponse<PageResult<FlowInstanceVO>> mine(@RequestParam(defaultValue = "1") long pageNo,
                                                        @RequestParam(defaultValue = "10") long pageSize) {
        return ApiResponse.success(flowService.mine(pageNo, pageSize));
    }

    @GetMapping("/{instanceId}")
    @PreAuthorize("hasAuthority('flow:todo:list')")
    public ApiResponse<FlowInstanceVO> detail(@PathVariable Long instanceId) {
        return ApiResponse.success(flowService.detail(instanceId));
    }

    /**
     * 按业务单据查流程（业务页面上显示当前审核状态）。
     */
    @GetMapping("/by-biz")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<FlowInstanceVO> byBiz(@RequestParam String bizType, @RequestParam String bizId) {
        return ApiResponse.success(flowService.byBiz(bizType, bizId));
    }

    private static Long requireTaskId(FlowActionRequest request) {
        if (request.taskId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "缺少任务 ID");
        }
        return request.taskId();
    }
}
