package com.jeff.bis.flow.vo;

import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 审核动作入参：单条通过/驳回、批量通过、撤回。
 *
 * @param taskId  任务 ID（单条审核时必填）
 * @param taskIds 任务 ID 列表（批量通过时必填）
 * @param comment 审核意见
 */
public record FlowActionRequest(
        Long taskId,
        List<Long> taskIds,
        @Size(max = 500, message = "审核意见不能超过 500")
        String comment) {
}
