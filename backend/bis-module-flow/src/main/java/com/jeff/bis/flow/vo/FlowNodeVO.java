package com.jeff.bis.flow.vo;

/**
 * 流程节点。
 */
public record FlowNodeVO(
        Long id,
        Integer seqNo,
        String name,
        String approveMode,
        String approverType,
        String approverValue,
        boolean allowSelfApprove) {
}
