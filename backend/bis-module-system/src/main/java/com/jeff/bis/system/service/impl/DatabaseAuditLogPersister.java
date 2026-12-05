package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.audit.AuditLogPersister;
import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.system.service.AuditLogService;
import org.springframework.stereotype.Component;

/**
 * 审计落库实现：把框架审计切面产生的记录写入 {@code SYS_AUDIT_LOG}。
 *
 * <p>注册为 Bean 后，{@code AuditAspect} 自动改用本实现，不再使用只写日志的默认实现。
 */
@Component
public class DatabaseAuditLogPersister implements AuditLogPersister {

    private final AuditLogService auditLogService;

    public DatabaseAuditLogPersister(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Override
    public void persist(AuditRecord record) {
        auditLogService.record(record);
    }
}
