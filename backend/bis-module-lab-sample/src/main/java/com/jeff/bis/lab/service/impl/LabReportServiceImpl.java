package com.jeff.bis.lab.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jeff.bis.flow.service.FlowService;
import com.jeff.bis.flow.vo.FlowInstanceVO;
import com.jeff.bis.flow.vo.FlowSubmitRequest;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.lab.constant.LabConstants;
import com.jeff.bis.lab.entity.LabApplyDO;
import com.jeff.bis.lab.entity.LabReportDO;
import com.jeff.bis.lab.entity.LabReportItemDO;
import com.jeff.bis.lab.mapper.LabApplyMapper;
import com.jeff.bis.lab.mapper.LabReportItemMapper;
import com.jeff.bis.lab.mapper.LabReportMapper;
import com.jeff.bis.lab.service.LabReportService;
import com.jeff.bis.lab.vo.LabItemVO;
import com.jeff.bis.lab.vo.LabReportSaveRequest;
import com.jeff.bis.lab.vo.LabReportVO;
import com.jeff.bis.system.service.UserHospitalService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 检验报告示例实现：业务状态由本模块维护，审核流转交给通用工作流。
 */
@Service
public class LabReportServiceImpl implements LabReportService {

    private final LabReportMapper reportMapper;
    private final LabReportItemMapper itemMapper;
    private final LabApplyMapper applyMapper;
    private final UserHospitalService userHospitalService;
    private final FlowService flowService;

    public LabReportServiceImpl(LabReportMapper reportMapper,
                                LabReportItemMapper itemMapper,
                                LabApplyMapper applyMapper,
                                UserHospitalService userHospitalService,
                                FlowService flowService) {
        this.reportMapper = reportMapper;
        this.itemMapper = itemMapper;
        this.applyMapper = applyMapper;
        this.userHospitalService = userHospitalService;
        this.flowService = flowService;
    }

    @Override
    public PageResult<LabReportVO> page(Long hospitalId, String keyword, long pageNo, long pageSize) {
        LambdaQueryWrapper<LabReportDO> wrapper = new LambdaQueryWrapper<>();
        if (hospitalId != null) {
            userHospitalService.assertHospitalAccess(hospitalId);
            wrapper.eq(LabReportDO::getHospitalId, hospitalId);
        }
        if (StringUtils.hasText(keyword)) {
            String value = keyword.trim();
            wrapper.and(condition -> condition.like(LabReportDO::getReportNo, value)
                    .or().like(LabReportDO::getPatientName, value));
        }
        wrapper.orderByDesc(LabReportDO::getCreateTime).orderByDesc(LabReportDO::getId);
        Page<LabReportDO> page = reportMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(this::toVO).toList(), page.getTotal());
    }

    @Override
    public LabReportVO detail(Long id) {
        LabReportDO report = requireReport(id);
        userHospitalService.assertHospitalAccess(report.getHospitalId());
        return toVO(report);
    }

    @Override
    @BisAudit(action = "lab:report-create", targetType = "lab_report")
    @Transactional
    public LabReportVO create(LabReportSaveRequest request) {
        userHospitalService.requireActiveHospital(request.hospitalId());
        ensureReportNoAvailable(request.hospitalId(), request.reportNo().trim(), null);
        LabApplyDO apply = ensureApply(request);
        LabReportDO report = new LabReportDO();
        report.setHospitalId(request.hospitalId());
        report.setApplyId(apply.getId());
        report.setPatientName(request.patientName().trim());
        report.setReportNo(request.reportNo().trim());
        report.setConclusion(trimToNull(request.conclusion()));
        report.setStatus(LabConstants.STATUS_DRAFT);
        report.setDeleted(0);
        report.setCreateBy("lab");
        report.setCreateTime(LocalDateTime.now());
        reportMapper.insert(report);
        saveItems(report.getId(), request.items());
        return toVO(requireReport(report.getId()));
    }

    @Override
    @BisAudit(action = "lab:report-update", targetType = "lab_report", targetId = "#id")
    @Transactional
    public LabReportVO update(Long id, LabReportSaveRequest request) {
        LabReportDO report = requireReport(id);
        userHospitalService.requireActiveHospital(report.getHospitalId());
        if (!LabConstants.STATUS_DRAFT.equals(report.getStatus())
                && !LabConstants.STATUS_REJECTED.equals(report.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "审核中或已通过的报告不能修改");
        }
        ensureReportNoAvailable(report.getHospitalId(), request.reportNo().trim(), id);
        reportMapper.update(null, new LambdaUpdateWrapper<LabReportDO>()
                .eq(LabReportDO::getId, id)
                .set(LabReportDO::getPatientName, request.patientName().trim())
                .set(LabReportDO::getReportNo, request.reportNo().trim())
                .set(LabReportDO::getConclusion, trimToNull(request.conclusion()))
                .set(LabReportDO::getUpdateTime, LocalDateTime.now()));
        itemMapper.delete(new LambdaQueryWrapper<LabReportItemDO>()
                .eq(LabReportItemDO::getReportId, id));
        saveItems(id, request.items());
        return toVO(requireReport(id));
    }

    @Override
    @BisAudit(action = "lab:report-submit", targetType = "lab_report", targetId = "#id")
    @Transactional
    public LabReportVO submit(Long id) {
        LabReportDO report = requireReport(id);
        userHospitalService.requireActiveHospital(report.getHospitalId());
        flowService.submit(new FlowSubmitRequest(LabConstants.BIZ_TYPE, String.valueOf(id), null));
        return toVO(requireReport(id));
    }

    private LabApplyDO ensureApply(LabReportSaveRequest request) {
        LabApplyDO apply = applyMapper.selectOne(new LambdaQueryWrapper<LabApplyDO>()
                .eq(LabApplyDO::getHospitalId, request.hospitalId())
                .eq(LabApplyDO::getApplyNo, request.applyNo().trim())
                .last("FETCH FIRST 1 ROWS ONLY"));
        if (apply != null) {
            return apply;
        }
        apply = new LabApplyDO();
        apply.setHospitalId(request.hospitalId());
        apply.setPatientName(request.patientName().trim());
        apply.setApplyNo(request.applyNo().trim());
        apply.setStatus(1);
        apply.setDeleted(0);
        apply.setCreateBy("lab");
        apply.setCreateTime(LocalDateTime.now());
        applyMapper.insert(apply);
        return apply;
    }

    private void saveItems(Long reportId, List<LabReportSaveRequest.Item> items) {
        LocalDateTime now = LocalDateTime.now();
        for (LabReportSaveRequest.Item item : items) {
            LabReportItemDO entity = new LabReportItemDO();
            entity.setReportId(reportId);
            entity.setItemName(item.itemName().trim());
            entity.setResultValue(trimToNull(item.resultValue()));
            entity.setUnit(trimToNull(item.unit()));
            entity.setReferenceRange(trimToNull(item.referenceRange()));
            entity.setSortOrder(item.sortOrder() == null ? 0 : item.sortOrder());
            itemMapper.insert(entity);
        }
    }

    private LabReportDO requireReport(Long id) {
        LabReportDO report = reportMapper.selectById(id);
        if (report == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "检验报告不存在");
        }
        return report;
    }

    private void ensureReportNoAvailable(Long hospitalId, String reportNo, Long excludeId) {
        LambdaQueryWrapper<LabReportDO> wrapper = new LambdaQueryWrapper<LabReportDO>()
                .eq(LabReportDO::getHospitalId, hospitalId)
                .eq(LabReportDO::getReportNo, reportNo);
        if (excludeId != null) {
            wrapper.ne(LabReportDO::getId, excludeId);
        }
        if (reportMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "报告号已存在：" + reportNo);
        }
    }

    private LabReportVO toVO(LabReportDO report) {
        List<LabItemVO> items = itemMapper.selectList(new LambdaQueryWrapper<LabReportItemDO>()
                        .eq(LabReportItemDO::getReportId, report.getId())
                        .orderByAsc(LabReportItemDO::getSortOrder))
                .stream()
                .map(item -> new LabItemVO(item.getId(), item.getItemName(), item.getResultValue(),
                        item.getUnit(), item.getReferenceRange(), item.getSortOrder()))
                .toList();
        FlowInstanceVO instance = flowService.byBiz(LabConstants.BIZ_TYPE, String.valueOf(report.getId()));
        return new LabReportVO(report.getId(), report.getHospitalId(), report.getApplyId(),
                report.getPatientName(), report.getReportNo(), report.getConclusion(), report.getStatus(),
                items, instance == null ? null : instance.id(), instance == null ? null : instance.status(),
                report.getCreateTime());
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
