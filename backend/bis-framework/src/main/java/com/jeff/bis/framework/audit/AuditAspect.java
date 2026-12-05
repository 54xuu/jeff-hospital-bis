package com.jeff.bis.framework.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

/**
 * 审计切面骨架：拦截 {@link BisAudit}，记录操作者、时间、动作、对象与结果。
 *
 * <p>持久化通过 {@link AuditLogPersister} 注入；系统管理模块提供落库实现后自动生效，
 * 未提供时使用 {@link LoggingAuditLogPersister} 写日志。切面只记录元数据，不记录方法参数，
 * 因此不会把口令、令牌或患者敏感信息写入审计。
 */
@Aspect
@Component
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);
    private static final String ANONYMOUS = "ANONYMOUS";

    private final AuditLogPersister persister;
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    public AuditAspect(ObjectProvider<AuditLogPersister> persisters) {
        this.persister = persisters.getIfAvailable(LoggingAuditLogPersister::new);
    }

    @Around("@annotation(bisAudit)")
    public Object audit(ProceedingJoinPoint joinPoint, BisAudit bisAudit) throws Throwable {
        String operator = currentOperator();
        String targetId = resolveTargetId(joinPoint, bisAudit.targetId());
        try {
            Object result = joinPoint.proceed();
            persist(new AuditRecord(operator, bisAudit.action(), bisAudit.targetType(), targetId,
                    AuditRecord.AuditResult.SUCCESS, null, LocalDateTime.now()));
            return result;
        } catch (Throwable ex) {
            persist(new AuditRecord(operator, bisAudit.action(), bisAudit.targetType(), targetId,
                    AuditRecord.AuditResult.FAILURE, ex.getClass().getName(), LocalDateTime.now()));
            throw ex;
        }
    }

    private void persist(AuditRecord record) {
        try {
            persister.persist(record);
        } catch (Exception ex) {
            log.error("审计记录写入失败：action={} operator={}", record.action(), record.operator(), ex);
        }
    }

    private String currentOperator() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ANONYMOUS;
        }
        return authentication.getName();
    }

    private String resolveTargetId(ProceedingJoinPoint joinPoint, String expression) {
        if (!StringUtils.hasText(expression)) {
            return null;
        }
        try {
            Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
            EvaluationContext context = new MethodBasedEvaluationContext(
                    joinPoint.getTarget(), method, joinPoint.getArgs(), parameterNameDiscoverer);
            Object value = expressionParser.parseExpression(expression).getValue(context);
            return value == null ? null : String.valueOf(value);
        } catch (Exception ex) {
            log.warn("审计对象标识解析失败：expression={}", expression, ex);
            return null;
        }
    }
}
