package com.ohmy12306.common;

/** 业务层只说明失败原因，让 Web 层决定如何响应。 */
public final class BusinessException extends RuntimeException {
    private final ErrorCode error;

    /** 预期的业务拒绝。 */
    public BusinessException(ErrorCode error) {
        this(error, null);
    }

    /** 转换底层异常时保留因果链，响应只用错误码的安全提示。 */
    public BusinessException(ErrorCode error, Throwable cause) {
        super(error.message(), cause);
        this.error = error;
    }

    /** 供统一异常处理器读取。 */
    public ErrorCode error() { return error; }
}
