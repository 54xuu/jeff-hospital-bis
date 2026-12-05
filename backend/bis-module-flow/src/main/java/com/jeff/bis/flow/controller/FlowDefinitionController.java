package com.jeff.bis.flow.controller;

import com.jeff.bis.flow.service.FlowService;
import com.jeff.bis.flow.vo.DefinitionSaveRequest;
import com.jeff.bis.flow.vo.FlowDefinitionVO;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 流程定义接口。
 */
@RestController
@RequestMapping("/api/flow/definition")
public class FlowDefinitionController {

    private final FlowService flowService;

    public FlowDefinitionController(FlowService flowService) {
        this.flowService = flowService;
    }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('flow:definition:list')")
    public ApiResponse<List<FlowDefinitionVO>> list() {
        return ApiResponse.success(flowService.definitions());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('flow:definition:save')")
    @BisAudit(action = "flow:definition-save", targetType = "flow_definition")
    public ApiResponse<FlowDefinitionVO> save(@Valid @RequestBody DefinitionSaveRequest request) {
        return ApiResponse.success(flowService.saveDefinition(request));
    }
}
