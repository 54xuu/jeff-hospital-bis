package com.jeff.bis.lab.flow;

import com.jeff.bis.flow.spi.FlowBizHandler;
import com.jeff.bis.flow.vo.FlowInstanceVO;
import com.jeff.bis.flow.service.FlowService;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.lab.constant.LabConstants;
import com.jeff.bis.lab.entity.LabReportDO;
import com.jeff.bis.lab.mapper.LabReportMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 检验报告接入审核工作流的示例实现。
 *
 * <p>业务状态由本模块自己维护：提交时必须是草稿或已驳回，通过后置为已通过，驳回置为已驳回，
 * 撤回回到草稿。引擎不直接改业务表。
 */
@Component
public class LabReportFlowHandler implements FlowBizHandler {

    private final LabReportMapper reportMapper;

    public LabReportFlowHandler(LabReportMapper reportMapper) {
        this.reportMapper = reportMapper;
    }

    @Override
    public String bizType() {
        return LabConstants.BIZ_TYPE;
    }

    @Override
    public Long hospitalId(String bizId) {
        return requireReport(bizId).getHospitalId();
    }

    @Override
    public void validateSubmit(String bizId, Long hospitalId) {
        LabReportDO report = requireReport(bizId);
        if (hospitalId != null && !hospitalId.equals(report.getHospitalId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权提交其它医院的报告");
        }
        if (!LabConstants.STATUS_DRAFT.equals(report.getStatus())
                && !LabConstants.STATUS_REJECTED.equals(report.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "只有草稿或已驳回的报告可以提交审核");
        }
        // 提交即进入审核中，避免在同一实例运行期间重复提交
        updateStatus(report.getId(), LabConstants.STATUS_PENDING);
    }

    @Override
    public String title(String bizId) {
        LabReportDO report = requireReport(bizId);
        return "检验报告 " + report.getReportNo() + "（" + report.getPatientName() + "）";
    }

    @Override
    public void onApproved(String bizId) {
        updateStatus(requireReport(bizId).getId(), LabConstants.STATUS_APPROVED);
    }

    @Override
    public void onRejected(String bizId, String comment) {
        updateStatus(requireReport(bizId).getId(), LabConstants.STATUS_REJECTED);
    }

    @Override
    public void onWithdrawn(String bizId) {
        updateStatus(requireReport(bizId).getId(), LabConstants.STATUS_DRAFT);
    }

    private LabReportDO requireReport(String bizId) {
        LabReportDO report;
        try {
            report = reportMapper.selectById(Long.valueOf(bizId));
        } catch (NumberFormatException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "报告 ID 不合法：" + bizId);
        }
        if (report == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "检验报告不存在");
        }
        return report;
    }

    private void updateStatus(Long id, String status) {
        reportMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<LabReportDO>()
                .eq(LabReportDO::getId, id)
                .set(LabReportDO::getStatus, status)
                .set(LabReportDO::getUpdateTime, LocalDateTime.now()));
    }
}
