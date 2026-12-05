package com.jeff.bis.framework.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 关键操作审计注解。标注在 Controller / Service 方法上，由 {@link AuditAspect} 记录
 * 操作者、时间、动作、对象与结果。
 *
 * <p>示例：{@code @BisAudit(action = "patient:view", targetType = "patient", targetId = "#id")}
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface BisAudit {

    /**
     * 动作标识，如 {@code patient:view}、{@code patient:update}、{@code permission:grant}。
     */
    String action();

    /**
     * 对象类型，如 {@code patient}、{@code role}。
     */
    String targetType() default "";

    /**
     * 对象标识的 SpEL 表达式（可引用方法参数，如 {@code #id}）。留空则不记录对象标识。
     */
    String targetId() default "";
}
