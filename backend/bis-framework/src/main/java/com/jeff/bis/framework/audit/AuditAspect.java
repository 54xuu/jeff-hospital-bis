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
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 审计切面：拦截 {@link BisAudit}，记录操作者、时间、动作、对象、结果、客户端与耗时。
 *
 * <p>持久化通过 {@link AuditLogPersister} 注入；系统管理模块提供落库实现后自动生效，
 * 未提供时使用 {@link LoggingAuditLogPersister} 写日志。切面只记录元数据，不记录方法参数，
 * 因此不会把口令、令牌或患者敏感信息写入审计。
 *
 * <p>优先级高于事务（{@code HIGHEST_PRECEDENCE + 100}，即包在事务外层）：先提交或回滚、再写审计，
 * 否则「业务失败回滚 + 审计却记录成功」或「业务成功但事务还没提交就记成功」都会出现。
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);
    private static final String ANONYMOUS = "ANONYMOUS";
    private static final int MAX_CLIENT_IP_LENGTH = 64;
    private static final int MAX_USER_AGENT_LENGTH = 255;
    private static final int MAX_DETAIL_LENGTH = 500;

    private final AuditLogPersister persister;
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    public AuditAspect(ObjectProvider<AuditLogPersister> persisters) {
        this.persister = persisters.getIfAvailable(LoggingAuditLogPersister::new);
    }

    @Around("@annotation(bisAudit)")
    public Object audit(ProceedingJoinPoint joinPoint, BisAudit bisAudit) throws Throwable {
        String operator = currentOperator();
        LoginUserSnapshot snapshot = currentUserSnapshot();
        String targetId = resolveTargetId(joinPoint, bisAudit.targetId());
        HttpServletRequest request = currentRequest();
        String clientIp = clientIp(request);
        String userAgent = truncate(request == null ? null : request.getHeader("User-Agent"), MAX_USER_AGENT_LENGTH);
        long startedAt = System.nanoTime();
        try {
            Object result = joinPoint.proceed();
            persist(record(operator, snapshot, bisAudit, targetId, AuditRecord.AuditResult.SUCCESS, null, null,
                    clientIp, userAgent, startedAt));
            return result;
        } catch (Throwable ex) {
            persist(record(operator, snapshot, bisAudit, targetId, AuditRecord.AuditResult.FAILURE,
                    ex.getClass().getName(), failureDetail(ex), clientIp, userAgent, startedAt));
            throw ex;
        }
    }

    private static AuditRecord record(String operator, LoginUserSnapshot snapshot, BisAudit bisAudit,
                                      String targetId, AuditRecord.AuditResult result, String errorType,
                                      String detail, String clientIp, String userAgent, long startedAt) {
        return new AuditRecord(operator, snapshot.userId(), bisAudit.action(), bisAudit.targetType(), targetId,
                result, errorType, detail, clientIp, userAgent, snapshot.hospitalId(),
                Duration.ofNanos(System.nanoTime() - startedAt).toMillis(), LocalDateTime.now());
    }

    /**
     * 失败原因：业务异常的提示是中文且面向用户（如「医院已停用」），记入 detail；
     * 其余异常只记类型，避免把 SQL、堆栈等内部细节写进审计。
     */
    private static String failureDetail(Throwable ex) {
        return ex instanceof com.jeff.bis.framework.common.BizException ? truncate(ex.getMessage(), MAX_DETAIL_LENGTH)
                : null;
    }

    private void persist(AuditRecord record) {
        try {
            persister.persist(record);
        } catch (Exception ex) {
            log.error("审计记录写入失败：action={} operator={}", record.action(), record.operator(), ex);
        }
    }

    /**
     * 当前登录用户的 ID 与默认医院；未登录时都是 {@code null}。
     */
    private LoginUserSnapshot currentUserSnapshot() {
        // 登录用户实体在系统模块，框架不反向依赖：按反射读取，取不到就留空
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        if (principal == null) {
            return LoginUserSnapshot.EMPTY;
        }
        try {
            Method userId = principal.getClass().getMethod("getUserId");
            Method hospitalId = principal.getClass().getMethod("getDefaultHospitalId");
            Object id = userId.invoke(principal);
            Object hospital = hospitalId.invoke(principal);
            return new LoginUserSnapshot(id instanceof Long value ? value : null,
                    hospital instanceof Long value ? value : null);
        } catch (ReflectiveOperationException ex) {
            return LoginUserSnapshot.EMPTY;
        }
    }

    private static HttpServletRequest currentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest()
                : null;
    }

    /**
     * 客户端 IP：优先取反向代理头（部署在 Nginx 之后时），否则取连接地址。
     */
    private static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return truncate(forwarded.split(",")[0].trim(), MAX_CLIENT_IP_LENGTH);
        }
        return truncate(request.getRemoteAddr(), MAX_CLIENT_IP_LENGTH);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    /**
     * 审计里需要的登录用户片段。
     */
    public record LoginUserSnapshot(Long userId, Long hospitalId) {
        static final LoginUserSnapshot EMPTY = new LoginUserSnapshot(null, null);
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
