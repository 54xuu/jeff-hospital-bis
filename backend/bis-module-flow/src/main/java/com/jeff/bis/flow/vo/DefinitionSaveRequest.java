package com.jeff.bis.flow.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 流程定义保存入参（整份替换节点）。
 *
 * @param bizType 业务类型
 * @param name    流程名称
 * @param status  状态：1 启用 / 0 停用
 * @param remark  备注
 * @param nodes   节点列表（按 seqNo 升序）
 */
public record DefinitionSaveRequest(
        @NotBlank(message = "业务类型不能为空")
        @Size(max = 64, message = "业务类型不能超过 64")
        String bizType,
        @NotBlank(message = "流程名称不能为空")
        @Size(max = 128, message = "流程名称不能超过 128")
        String name,
        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,
        @Size(max = 255, message = "备注不能超过 255")
        String remark,
        @NotEmpty(message = "至少需要一个节点")
        @Valid
        List<Node> nodes) {

    /**
     * 节点入参。
     *
     * @param seqNo            顺序（从 1 开始）
     * @param name             节点名称
     * @param approveMode      审核方式：ANY / ALL
     * @param approverType     审核人类型：ROLE / USER
     * @param approverValue    角色编码或用户 ID
     * @param allowSelfApprove 是否允许发起人审核自己
     */
    public record Node(
            @NotNull(message = "节点顺序不能为空")
            @Min(value = 1, message = "节点顺序从 1 开始")
            Integer seqNo,
            @NotBlank(message = "节点名称不能为空")
            @Size(max = 128, message = "节点名称不能超过 128")
            String name,
            @NotBlank(message = "审核方式不能为空")
            @Pattern(regexp = "^(ANY|ALL)$", message = "审核方式只能为 ANY 或 ALL")
            String approveMode,
            @NotBlank(message = "审核人类型不能为空")
            @Pattern(regexp = "^(ROLE|USER)$", message = "审核人类型只能为 ROLE 或 USER")
            String approverType,
            @NotBlank(message = "审核人不能为空")
            @Size(max = 128, message = "审核人不能超过 128")
            String approverValue,
            Boolean allowSelfApprove) {
    }
}
