package com.jeff.bis.system.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.entity.SysJobDO;
import com.jeff.bis.system.entity.SysJobLogDO;
import com.jeff.bis.system.mapper.SysJobLogMapper;
import com.jeff.bis.system.mapper.SysJobMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 定时任务：列表、启停、立即执行与执行日志。
 *
 * <p>调度器每 30 秒扫描一次启用的任务，按 Cron 的「下一次执行时间」判断是否到期；
 * 单实例部署下不会重复触发。任务执行结果（含失败原因）写入 {@code SYS_JOB_LOG}。
 */
@Service
public class JobService {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);
    private static final int STATUS_ENABLED = 1;
    private static final String TRIGGER_CRON = "CRON";
    private static final String TRIGGER_MANUAL = "MANUAL";
    private static final int MAX_MESSAGE_LENGTH = 1000;

    private final SysJobMapper jobMapper;
    private final SysJobLogMapper jobLogMapper;
    private final Map<String, BisJobHandler> handlers;

    public JobService(SysJobMapper jobMapper, SysJobLogMapper jobLogMapper, List<BisJobHandler> handlerList) {
        this.jobMapper = jobMapper;
        this.jobLogMapper = jobLogMapper;
        this.handlers = handlerList.stream()
                .collect(Collectors.toMap(BisJobHandler::code, Function.identity(), (first, second) -> first));
        log.info("已注册定时任务处理器：{}", handlers.keySet());
    }

    public List<SysJobDO> list() {
        return jobMapper.selectList(new LambdaQueryWrapper<SysJobDO>().orderByAsc(SysJobDO::getCode));
    }

    @Transactional
    public void updateStatus(Long id, Integer status) {
        SysJobDO existing = requireJob(id);
        jobMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysJobDO>()
                .eq(SysJobDO::getId, id)
                .set(SysJobDO::getStatus, status)
                .set(SysJobDO::getUpdateTime, LocalDateTime.now()));
        log.info("定时任务 {} 状态改为 {}", existing.getCode(), status);
    }

    /**
     * 立即执行一次（手工触发）。
     */
    public SysJobLogDO runNow(String code) {
        SysJobDO job = jobMapper.selectOne(new LambdaQueryWrapper<SysJobDO>().eq(SysJobDO::getCode, code));
        if (job == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务不存在：" + code);
        }
        return execute(job, TRIGGER_MANUAL);
    }

    public PageResult<SysJobLogDO> logs(String jobCode, long pageNo, long pageSize) {
        LambdaQueryWrapper<SysJobLogDO> wrapper = new LambdaQueryWrapper<SysJobLogDO>()
                .orderByDesc(SysJobLogDO::getStartTime);
        if (StringUtils.hasText(jobCode)) {
            wrapper.eq(SysJobLogDO::getJobCode, jobCode);
        }
        IPage<SysJobLogDO> page = jobLogMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal());
    }

    /**
     * 调度器调用：执行到期的启用任务。
     */
    public void dispatchDueJobs() {
        for (SysJobDO job : list()) {
            if (!Integer.valueOf(STATUS_ENABLED).equals(job.getStatus()) || !StringUtils.hasText(job.getCron())) {
                continue;
            }
            try {
                CronExpression cron = CronExpression.parse(job.getCron());
                LocalDateTime reference = job.getLastRunAt() == null ? LocalDateTime.now().minusMinutes(1)
                        : job.getLastRunAt();
                LocalDateTime next = cron.next(reference);
                if (next != null && !next.isAfter(LocalDateTime.now())) {
                    execute(job, TRIGGER_CRON);
                }
            } catch (IllegalArgumentException ex) {
                log.warn("任务 {} 的 Cron 表达式不合法：{}", job.getCode(), job.getCron());
            }
        }
    }

    /**
     * 执行任务并写日志；任务失败不影响其它任务。
     */
    SysJobLogDO execute(SysJobDO job, String triggerType) {
        BisJobHandler handler = handlers.get(job.getHandler());
        LocalDateTime start = LocalDateTime.now();
        String result;
        String message;
        if (handler == null) {
            result = "FAILURE";
            message = "未找到任务处理器：" + job.getHandler();
        } else {
            try {
                message = truncate(handler.execute());
                result = "SUCCESS";
            } catch (RuntimeException ex) {
                result = "FAILURE";
                message = truncate(ex.getMessage() == null ? ex.getClass().getName() : ex.getMessage());
                log.error("定时任务 {} 执行失败", job.getCode(), ex);
            }
        }
        LocalDateTime end = LocalDateTime.now();
        SysJobLogDO entity = new SysJobLogDO();
        entity.setJobCode(job.getCode());
        entity.setJobName(job.getName());
        entity.setTriggerType(triggerType);
        entity.setStartTime(start);
        entity.setEndTime(end);
        entity.setDurationMs((int) Duration.between(start, end).toMillis());
        entity.setResult(result);
        entity.setMessage(message);
        jobLogMapper.insert(entity);
        jobMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysJobDO>()
                .eq(SysJobDO::getId, job.getId())
                .set(SysJobDO::getLastRunAt, end));
        return entity;
    }

    private SysJobDO requireJob(Long id) {
        SysJobDO job = jobMapper.selectById(id);
        if (job == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务不存在");
        }
        return job;
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= MAX_MESSAGE_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_MESSAGE_LENGTH);
    }
}
