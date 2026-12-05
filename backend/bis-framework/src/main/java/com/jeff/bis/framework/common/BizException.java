package com.jeff.bis.framework.common;

/**
 * 业务异常。抛出后由 {@code GlobalExceptionHandler} 转换为统一响应信封。
 *
 * <p>注意：异常信息会返回给前端，禁止携带口令、令牌或不必要的患者敏感信息。
 */
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    public BizException(String msg) {
        this(ErrorCode.BIZ_ERROR, msg);
    }

    public BizException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMsg());
    }

    public BizException(ErrorCode errorCode, String msg) {
        super(msg);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public int getCode() {
        return errorCode.getCode();
    }

    public int getHttpStatus() {
        return errorCode.getHttpStatus();
    }
}
