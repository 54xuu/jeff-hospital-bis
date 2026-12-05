package com.jeff.bis.lab.service;

import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.lab.vo.LabReportSaveRequest;
import com.jeff.bis.lab.vo.LabReportVO;

/**
 * 检验报告示例：分页、详情、录入修改、提交审核（提交走通用工作流）。
 */
public interface LabReportService {

    PageResult<LabReportVO> page(Long hospitalId, String keyword, long pageNo, long pageSize);

    LabReportVO detail(Long id);

    LabReportVO create(LabReportSaveRequest request);

    LabReportVO update(Long id, LabReportSaveRequest request);

    /**
     * 提交审核：校验业务状态后调用工作流引擎。
     */
    LabReportVO submit(Long id);
}
