package com.jeff.bis.framework.audit;

import java.time.LocalDateTime;

/**
 * 审计记录：操作者、时间、动作、对象、结果与客户端信息。
 *
 * <p>不包含口令、令牌与患者敏感字段；失败原因只记录异常类型与业务提示，细节留在应用日志。
 * {@code detail} 为可选的补充说明（如登录失败原因、变更后的权限码集合），禁止写入敏感信息。
 *
 * @param operator   操作者用户名（未登录为 {@code ANONYMOUS}）
 * @param operatorId 操作者用户 ID（未登录为空）
 * @param action     动作标识
 * @param targetType 对象类型
 * @param targetId   对象标识
 * @param result     结果
 * @param errorType  失败时的异常类型
 * @param detail     补充说明（可为空）
 * @param clientIp   客户端 IP
 * @param userAgent  客户端标识（浏览器 User-Agent，截断保存）
 * @param hospitalId 操作发生时的默认医院
 * @param durationMs 处理耗时（毫秒）
 * @param occurredAt 发生时间
 */
public record AuditRecord(
        String operator,
        Long operatorId,
        String action,
        String targetType,
        String targetId,
        AuditResult result,
        String errorType,
        String detail,
        String clientIp,
        String userAgent,
        Long hospitalId,
        Long durationMs,
        LocalDateTime occurredAt) {

    /** 兼容旧调用：不含账号 ID、客户端与耗时 */
    public AuditRecord(String operator,
                       String action,
                       String targetType,
                       String targetId,
                       AuditResult result,
                       String errorType,
                       LocalDateTime occurredAt) {
        this(operator, null, action, targetType, targetId, result, errorType, null, null, null, null, null, occurredAt);
    }

    /** 兼容旧调用：含补充说明 */
    public AuditRecord(String operator,
                       String action,
                       String targetType,
                       String targetId,
                       AuditResult result,
                       String errorType,
                       String detail,
                       LocalDateTime occurredAt) {
        this(operator, null, action, targetType, targetId, result, errorType, detail, null, null, null, null,
                occurredAt);
    }

    public enum AuditResult {
        SUCCESS,
        FAILURE
    }
}
