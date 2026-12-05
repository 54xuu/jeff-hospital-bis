package com.jeff.bis.system.vo;

import java.time.LocalDateTime;

/**
 * 审计日志返回结构。
 *
 * @param id          主键（雪花 ID，JSON 中为字符串）
 * @param operator    操作者用户名
 * @param operatorId  操作者用户 ID
 * @param action      动作标识
 * @param targetType  对象类型
 * @param targetId    对象标识
 * @param target      对象摘要（{@code 对象类型:对象标识}）
 * @param result      结果：SUCCESS / FAILURE
 * @param errorType   失败时的异常类型
 * @param detail      补充说明
 * @param clientIp    客户端 IP
 * @param userAgent   客户端标识
 * @param hospitalId  操作发生时的默认医院
 * @param durationMs  处理耗时（毫秒）
 * @param createTime  发生时间
 */
public record AuditLogVO(
        Long id,
        String operator,
        Long operatorId,
        String action,
        String targetType,
        String targetId,
        String target,
        String result,
        String errorType,
        String detail,
        String clientIp,
        String userAgent,
        Long hospitalId,
        Integer durationMs,
        LocalDateTime createTime) {
}
