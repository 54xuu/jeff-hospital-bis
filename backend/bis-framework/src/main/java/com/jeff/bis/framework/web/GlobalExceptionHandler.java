package com.jeff.bis.framework.web;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 全局异常处理：把各类异常统一转换为 {@link ApiResponse} 信封。
 *
 * <p>安全相关异常（{@link AuthenticationException} / {@link AccessDeniedException}）必须在此显式处理，
 * 否则会被兜底处理器吞掉并返回 500，导致权限校验失效的语义丢失。
 *
 * <p>唯一约束冲突（{@link DuplicateKeyException} / {@link DataIntegrityViolationException}）一律返回 409 与明确中文错误：
 * 达梦驱动把唯一冲突翻译成 {@code DataIntegrityViolationException}（SQLState 23000、错误码 -6602），
 * 只有部分驱动会翻译成 {@code DuplicateKeyException}，因此这里按异常类型与异常链双重识别，
 * 兜底处理器同样做识别，保证任何路径下的唯一冲突都不会漏成 500。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 从数据库报错中提取约束名：达梦报错形如 {@code Violate unique constraint on [表名][索引名]} */
    private static final Pattern CONSTRAINT_PATTERN =
            Pattern.compile("\\[([A-Za-z0-9_$#]+)\\]\\[([A-Za-z0-9_$#]+)\\]");

    private static final String UNIQUE_CONFLICT_MSG = "数据已存在：违反唯一约束，请确认编码或名称未重复";

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> handleBizException(BizException ex) {
        return build(ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        return build(ErrorCode.BAD_REQUEST, "参数校验失败：" + fieldMessages(ex));
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiResponse<Void>> handleBindException(BindException ex) {
        return build(ErrorCode.BAD_REQUEST, "参数校验失败：" + fieldMessages(ex));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        return build(ErrorCode.BAD_REQUEST, "参数校验失败：" + ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException ex) {
        log.warn("请求体解析失败：{}", ex.getMessage());
        return build(ErrorCode.BAD_REQUEST, "请求体格式不正确");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException ex) {
        return build(ErrorCode.NOT_FOUND, "资源不存在：" + ex.getResourcePath());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        log.warn("越权访问被拒绝：{}", ex.getMessage());
        return build(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.getMsg());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthentication(AuthenticationException ex) {
        log.warn("认证失败：{}", ex.getMessage());
        return build(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.getMsg());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateKey(DuplicateKeyException ex) {
        log.warn("唯一约束冲突：{}", ex.getMessage());
        return build(ErrorCode.CONFLICT, uniqueConflictMessage(ex));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        if (isUniqueViolation(ex)) {
            log.warn("唯一约束冲突：{}", ex.getMessage());
            return build(ErrorCode.CONFLICT, uniqueConflictMessage(ex));
        }
        log.warn("数据完整性校验失败：{}", ex.getMessage());
        return build(ErrorCode.CONFLICT, "数据完整性校验未通过，请检查填写内容是否合法");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        if (isUniqueViolation(ex)) {
            log.warn("唯一约束冲突：{}", ex.getMessage());
            return build(ErrorCode.CONFLICT, uniqueConflictMessage(ex));
        }
        log.error("未处理异常", ex);
        return build(ErrorCode.INTERNAL_ERROR, "系统内部错误，请联系管理员");
    }

    /**
     * 判断异常链中是否存在唯一约束冲突：按报错文本（达梦 / Oracle / PostgreSQL 通用）与标准 SQLState 23505 识别。
     */
    private static boolean isUniqueViolation(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null
                    && (message.toUpperCase(Locale.ROOT).contains("UNIQUE CONSTRAINT") || message.contains("唯一约束"))) {
                return true;
            }
            if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
            if (cause.getCause() == cause) {
                break;
            }
        }
        return false;
    }

    /**
     * 唯一冲突提示：尽量带上约束名，便于定位是哪个业务编码重复。
     */
    private static String uniqueConflictMessage(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null) {
                Matcher matcher = CONSTRAINT_PATTERN.matcher(message);
                if (matcher.find()) {
                    return "数据已存在：违反唯一约束 " + matcher.group(2) + "，请确认编码或名称未重复";
                }
            }
            if (cause.getCause() == cause) {
                break;
            }
        }
        return UNIQUE_CONFLICT_MSG;
    }

    private String fieldMessages(BindException ex) {
        return ex.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("；"));
    }

    private String formatFieldError(FieldError fieldError) {
        return fieldError.getField() + " " + fieldError.getDefaultMessage();
    }

    private ResponseEntity<ApiResponse<Void>> build(ErrorCode errorCode, String msg) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(ApiResponse.fail(errorCode, msg));
    }
}
