package com.jeff.bis.framework.web;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 全局异常处理单元测试：405、缺参、类型不匹配与中文提示。
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void methodNotSupportedReturns405WithChineseHint() {
        HttpRequestMethodNotSupportedException ex =
                new HttpRequestMethodNotSupportedException("POST", Set.of("GET"));

        ResponseEntity<ApiResponse<Void>> response = handler.handleMethodNotSupported(ex);

        assertThat(response.getStatusCode().value()).isEqualTo(405);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(ErrorCode.METHOD_NOT_ALLOWED.getCode());
        assertThat(response.getBody().getMsg()).contains("不支持的请求方法：POST").contains("只支持 GET");
    }

    @Test
    void missingParameterReturns400NamingTheParameter() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleMissingParameter(
                new MissingServletRequestParameterException("hospitalId", "Long"));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getMsg()).isEqualTo("缺少必需的参数：hospitalId");
    }

    @Test
    void typeMismatchReturns400NamingTheParameter() {
        MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
                "abc", Long.class, "id", null, new NumberFormatException("For input string: \"abc\""));

        ResponseEntity<ApiResponse<Void>> response = handler.handleTypeMismatch(ex);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getMsg()).isEqualTo("参数类型不正确：id");
    }

    @Test
    void bindingTypeMismatchIsTranslatedToChinese() {
        // 查询对象上的类型转换失败走 BindException，Spring 默认消息是英文
        BindException ex = new BindException(new Object(), "query");
        BeanPropertyBindingResult result = (BeanPropertyBindingResult) ex.getBindingResult();
        result.addError(new FieldError("query", "hospitalId", "abc", true,
                new String[]{"typeMismatch"}, null,
                "Failed to convert property value of type 'java.lang.String' to required type 'java.lang.Long'"));

        ResponseEntity<ApiResponse<Void>> response = handler.handleBindException(ex);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getMsg()).isEqualTo("参数校验失败：hospitalId 类型不正确");
    }

    @Test
    void accessDeniedStaysForbidden() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleAccessDenied(
                new org.springframework.security.access.AccessDeniedException("denied"));

        assertThat(response.getStatusCode().value()).isEqualTo(403);
        assertThat(response.getBody().getMsg()).isEqualTo(ErrorCode.FORBIDDEN.getMsg());
    }

    @Test
    void unexpectedExceptionHidesInternalDetails() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleUnexpected(new IllegalStateException("内部细节"));

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().getMsg()).isEqualTo("系统内部错误，请联系管理员");
    }
}
