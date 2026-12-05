package com.jeff.bis.system.vo;

import java.time.LocalDateTime;

/**
 * 审计日志返回结构。
 *
 * @param id          主键（雪花 ID，JSON 中为字符串）
 * @param operator    操作者用户名
 * @param action      动作标识
 * @param targetType  对象类型
 * @param targetId    对象标识
 * @param target      对象摘要（{@code 对象类型:对象标识}）
 * @param result      结果：SUCCESS / FAILURE
 * @param detail      补充说明
 * @param remark      补充说明（与 {@code detail} 同值，兼容前端字段名）
 * @param operateTime 发生时间
 * @param createTime  发生时间（与 {@code operateTime} 同值）
 */
public record AuditLogVO(
        Long id,
        String operator,
        String action,
        String targetType,
        String targetId,
        String target,
        String result,
        String detail,
        String remark,
        LocalDateTime operateTime,
        LocalDateTime createTime) {
}
