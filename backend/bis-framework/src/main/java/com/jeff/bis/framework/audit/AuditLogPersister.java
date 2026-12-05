package com.jeff.bis.framework.audit;

/**
 * 审计记录持久化接口。系统管理模块提供落库实现；未提供实现时使用
 * {@link LoggingAuditLogPersister} 仅写日志，保证审计不丢失。
 */
public interface AuditLogPersister {

    /**
     * 持久化一条审计记录。实现不得抛出异常影响业务流程。
     */
    void persist(AuditRecord record);
}
