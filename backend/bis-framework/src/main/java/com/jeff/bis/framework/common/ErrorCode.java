package com.jeff.bis.framework.common;

/**
 * 全局错误码。
 *
 * <p>{@code code} 是响应信封中的业务码（成功为 0），{@code httpStatus} 是 HTTP 状态码。
 * 业务规则失败（{@link #BIZ_ERROR}）保持 HTTP 200，由前端依据 {@code code != 0} 统一处理；
 * 参数、认证、授权、资源与系统级错误使用对应 HTTP 状态码。
 */
public enum ErrorCode {

    SUCCESS(0, 200, "成功"),
    BAD_REQUEST(400, 400, "请求参数不合法"),
    UNAUTHORIZED(401, 401, "未登录或会话已失效"),
    FORBIDDEN(403, 403, "没有访问权限"),
    NOT_FOUND(404, 404, "资源不存在"),
    METHOD_NOT_ALLOWED(405, 405, "不支持的请求方法"),
    CONFLICT(409, 409, "数据冲突"),
    INTERNAL_ERROR(500, 500, "系统内部错误"),
    BIZ_ERROR(1000, 200, "业务处理失败");

    private final int code;
    private final int httpStatus;
    private final String msg;

    ErrorCode(int code, int httpStatus, String msg) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.msg = msg;
    }

    public int getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getMsg() {
        return msg;
    }
}
