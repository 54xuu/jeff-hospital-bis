package com.jeff.bis.lab.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 检验报告（含明细与审核状态）。
 */
public record LabReportVO(
        Long id,
        Long hospitalId,
        Long applyId,
        String patientName,
        String reportNo,
        String conclusion,
        String status,
        List<LabItemVO> items,
        Long flowInstanceId,
        String flowStatus,
        LocalDateTime createTime) {
}
