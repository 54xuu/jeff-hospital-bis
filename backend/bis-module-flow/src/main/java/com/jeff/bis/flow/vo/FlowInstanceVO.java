package com.jeff.bis.flow.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例（含流转历史）。
 */
public record FlowInstanceVO(
        Long id,
        String bizType,
        String bizId,
        String title,
        Long hospitalId,
        Long deptId,
        String status,
        Integer currentSeq,
        Long initiatorId,
        String initiatorName,
        LocalDateTime submitTime,
        LocalDateTime endTime,
        String remark,
        List<FlowTaskVO> history) {
}
