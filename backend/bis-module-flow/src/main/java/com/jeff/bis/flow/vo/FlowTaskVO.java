package com.jeff.bis.flow.vo;

import java.time.LocalDateTime;

/**
 * 审核任务。
 */
public record FlowTaskVO(
        Long id,
        Long instanceId,
        String bizType,
        String bizId,
        String title,
        Long hospitalId,
        Long deptId,
        Integer seqNo,
        String nodeName,
        String status,
        String initiatorName,
        String approverName,
        String comment,
        LocalDateTime submitTime,
        LocalDateTime handleTime) {
}
