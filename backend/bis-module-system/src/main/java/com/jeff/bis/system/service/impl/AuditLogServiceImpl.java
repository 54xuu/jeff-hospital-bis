package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.entity.SysAuditLogDO;
import com.jeff.bis.system.mapper.SysAuditLogMapper;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.vo.AuditLogPageQuery;
import com.jeff.bis.system.vo.AuditLogVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 审计日志实现。写入使用独立事务，业务回滚时审计记录仍保留。
 */
@Service
public class AuditLogServiceImpl implements AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogServiceImpl.class);

    private static final String ANONYMOUS = "ANONYMOUS";
    private static final int MAX_DETAIL_LENGTH = 500;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysAuditLogMapper auditLogMapper;

    public AuditLogServiceImpl(SysAuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditRecord record) {
        try {
            SysAuditLogDO entity = new SysAuditLogDO();
            entity.setOperator(StringUtils.hasText(record.operator()) ? record.operator() : ANONYMOUS);
            entity.setAction(record.action());
            entity.setTargetType(record.targetType());
            entity.setTargetId(record.targetId());
            entity.setResult(record.result() == null ? null : record.result().name());
            entity.setDetail(truncate(record.detail()));
            entity.setOperatorId(record.operatorId());
            entity.setClientIp(truncate(record.clientIp()));
            entity.setUserAgent(truncate(record.userAgent()));
            entity.setHospitalId(record.hospitalId());
            entity.setErrorType(truncate(record.errorType()));
            entity.setDurationMs(record.durationMs() == null ? null : record.durationMs().intValue());
            entity.setCreateTime(record.occurredAt() == null ? LocalDateTime.now() : record.occurredAt());
            auditLogMapper.insert(entity);
        } catch (Exception ex) {
            log.error("审计记录写入失败：action={} operator={}", record.action(), record.operator(), ex);
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String operator, String action, String targetType, String targetId,
                       AuditRecord.AuditResult result, String detail) {
        record(new AuditRecord(operator, action, targetType, targetId, result, null, detail, LocalDateTime.now()));
    }

    @Override
    public PageResult<AuditLogVO> page(AuditLogPageQuery query) {
        LambdaQueryWrapper<SysAuditLogDO> wrapper = new LambdaQueryWrapper<SysAuditLogDO>()
                .orderByDesc(SysAuditLogDO::getCreateTime);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(condition -> condition
                    .like(SysAuditLogDO::getOperator, keyword)
                    .or().like(SysAuditLogDO::getAction, keyword)
                    .or().like(SysAuditLogDO::getTargetId, keyword)
                    .or().like(SysAuditLogDO::getClientIp, keyword));
        }
        if (StringUtils.hasText(query.getAction())) {
            wrapper.eq(SysAuditLogDO::getAction, query.getAction().trim());
        }
        if (StringUtils.hasText(query.getResult())) {
            wrapper.eq(SysAuditLogDO::getResult, query.getResult().trim());
        }
        LocalDateTime startTime = parseTime(query.getStartTime(), false);
        if (startTime != null) {
            wrapper.ge(SysAuditLogDO::getCreateTime, startTime);
        }
        LocalDateTime endTime = parseTime(query.getEndTime(), true);
        if (endTime != null) {
            wrapper.le(SysAuditLogDO::getCreateTime, endTime);
        }
        IPage<SysAuditLogDO> page = auditLogMapper.selectPage(query.toPage(), wrapper);
        List<AuditLogVO> list = page.getRecords().stream().map(AuditLogServiceImpl::toVO).toList();
        return PageResult.of(list, page.getTotal());
    }

    private static AuditLogVO toVO(SysAuditLogDO entity) {
        String target = StringUtils.hasText(entity.getTargetType())
                ? entity.getTargetType() + (StringUtils.hasText(entity.getTargetId()) ? ":" + entity.getTargetId() : "")
                : entity.getTargetId();
        return new AuditLogVO(entity.getId(), entity.getOperator(), entity.getOperatorId(), entity.getAction(),
                entity.getTargetType(), entity.getTargetId(), target, entity.getResult(), entity.getErrorType(),
                entity.getDetail(), entity.getClientIp(), entity.getUserAgent(), entity.getHospitalId(),
                entity.getDurationMs(), entity.getCreateTime());
    }

    /**
     * 按列宽截断：detail 500、IP 64、UA 255、错误类型 128。
     */
    private static String truncate(String value) {
        return value == null || value.length() <= MAX_DETAIL_LENGTH
                ? value
                : value.substring(0, MAX_DETAIL_LENGTH);
    }

    /**
     * 解析查询时间：支持 ISO 日期时间、{@code yyyy-MM-dd HH:mm:ss} 与 {@code yyyy-MM-dd}。
     * 仅日期时，开始时间取当天 00:00:00，结束时间取当天 23:59:59.999999999。
     */
    private static LocalDateTime parseTime(String value, boolean endOfDay) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {
            // 继续尝试其余格式
        }
        try {
            return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
        } catch (DateTimeParseException ignored) {
            // 继续尝试其余格式
        }
        try {
            LocalDate date = LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE);
            return endOfDay ? date.atTime(23, 59, 59, 999_999_999) : date.atStartOfDay();
        } catch (DateTimeParseException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "时间格式不正确：" + text);
        }
    }
}
