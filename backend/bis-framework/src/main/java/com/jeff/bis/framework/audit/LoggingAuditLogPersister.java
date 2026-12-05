package com.jeff.bis.framework.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 默认审计持久化实现：只写日志（logger 名 {@code BIS_AUDIT}）。
 *
 * <p>系统管理模块提供 {@link AuditLogPersister} 的落库实现后，本类不再被使用。
 */
public class LoggingAuditLogPersister implements AuditLogPersister {

    private static final Logger auditLog = LoggerFactory.getLogger("BIS_AUDIT");

    @Override
    public void persist(AuditRecord record) {
        auditLog.info("operator={} action={} targetType={} targetId={} result={} errorType={} detail={} occurredAt={}",
                record.operator(), record.action(), record.targetType(), record.targetId(),
                record.result(), record.errorType(), record.detail(), record.occurredAt());
    }
}
