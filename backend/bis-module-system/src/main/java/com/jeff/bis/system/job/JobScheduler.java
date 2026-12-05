package com.jeff.bis.system.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务调度器：每 30 秒扫描一次到期的任务。
 *
 * <p>单实例部署足够；多实例部署时需要加分布式锁，本项目按单实例交付，多实例不在范围内。
 */
@Component
@EnableScheduling
public class JobScheduler {

    private static final Logger log = LoggerFactory.getLogger(JobScheduler.class);

    private final JobService jobService;

    public JobScheduler(JobService jobService) {
        this.jobService = jobService;
    }

    @Scheduled(fixedDelayString = "${bis.job.scan-interval-ms:30000}", initialDelay = 15000)
    public void scan() {
        try {
            jobService.dispatchDueJobs();
        } catch (RuntimeException ex) {
            log.error("定时任务扫描失败", ex);
        }
    }
}
