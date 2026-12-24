package com.ohmy12306.common;

/** 通用类别本身也可以直接作为错误码，领域错误则复用其分类。 */
public enum ErrorCategory implements ErrorCode {
    INVALID_ARGUMENT("请求参数有误"),
    UNAUTHENTICATED("请先登录"),
    FORBIDDEN("无权访问"),
    NOT_FOUND("资源不存在"),
    METHOD_NOT_ALLOWED("请求方法不支持"),
    UNSUPPORTED_MEDIA_TYPE("请求内容类型不支持"),
    CONFLICT("业务冲突"),
    INTERNAL_ERROR("系统内部错误"),
    SERVICE_UNAVAILABLE("服务暂不可用");

    private final String message;

    /** 每个类别只绑定安全的默认提示。 */
    ErrorCategory(String message) {
        this.message = message;
    }

    /** 枚举名属于公开协议。 */
    public String code() { return name(); }

    /** 通用提示可直接返回。 */
    public String message() { return message; }

    /** 通用码无须额外查找分类。 */
    public ErrorCategory category() { return this; }
}
