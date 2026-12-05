package com.jeff.bis.system.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * 内置任务：清理超过保留天数的审计日志。
 *
 * <p>用迁移账号执行（应用账号对审计表没有 DELETE 权限）；保留天数由
 * {@code bis.job.audit-retain-days} 配置，默认 365 天。任务在 `SYS_JOB` 里默认停用，需管理员确认后启用。
 */
@Component
public class AuditCleanupJobHandler implements BisJobHandler {

    private static final Logger log = LoggerFactory.getLogger(AuditCleanupJobHandler.class);

    private final MigrationJdbc migrationJdbc;
    private final int retainDays;

    public AuditCleanupJobHandler(MigrationJdbc migrationJdbc,
                                  @Value("${bis.job.audit-retain-days:365}") int retainDays) {
        this.migrationJdbc = migrationJdbc;
        this.retainDays = Math.max(30, retainDays);
    }

    @Override
    public String code() {
        return "auditCleanupJob";
    }

    @Override
    public String execute() {
        // 截止时间在 Java 里算好再作为参数传入，避免依赖数据库的日期函数（达梦 / MySQL 语法不同）
        java.time.LocalDateTime cutoff = java.time.LocalDateTime.now().minusDays(retainDays);
        String sql = "DELETE FROM SYS_AUDIT_LOG WHERE CREATE_TIME < ?";
        try (Connection connection = migrationJdbc.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, java.sql.Timestamp.valueOf(cutoff));
            int deleted = statement.executeUpdate();
            log.info("审计日志清理完成：保留 {} 天，删除 {} 条", retainDays, deleted);
            return "删除 " + deleted + " 条超过 " + retainDays + " 天的审计日志";
        } catch (SQLException ex) {
            throw new IllegalStateException("审计日志清理失败：" + ex.getMessage(), ex);
        }
    }
}
