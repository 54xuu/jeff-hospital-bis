package com.jeff.bis.framework.common;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * 统一响应信封：{@code {"code": 0, "data": ..., "msg": "..."}}。
 *
 * <p>约定：成功时 {@code code = 0}；失败时 {@code code} 为 {@link ErrorCode#getCode()}，
 * HTTP 状态码由 {@link ErrorCode#getHttpStatus()} 决定。
 *
 * @param <T> 业务数据类型
 */
@JsonPropertyOrder({"code", "data", "msg"})
public class ApiResponse<T> {

    private int code;
    private T data;
    private String msg;

    public ApiResponse() {
    }

    public ApiResponse(int code, T data, String msg) {
        this.code = code;
        this.data = data;
        this.msg = msg;
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(ErrorCode.SUCCESS.getCode(), data, ErrorCode.SUCCESS.getMsg());
    }

    public static ApiResponse<Void> success() {
        return success(null);
    }

    public static <T> ApiResponse<T> fail(ErrorCode errorCode) {
        return new ApiResponse<>(errorCode.getCode(), null, errorCode.getMsg());
    }

    public static <T> ApiResponse<T> fail(ErrorCode errorCode, String msg) {
        return new ApiResponse<>(errorCode.getCode(), null, msg);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }
}
