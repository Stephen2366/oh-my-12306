package com.ohmy12306.common;

/** 对外固定三个 JSON 字段。DTO 自行将 ID 转为字符串，金额等数值仍保留原类型。 */
public record Result<T>(String code, String message, T data) {
    /** 无载荷操作传 null，序列化时仍保留 data。 */
    public static <T> Result<T> success(T data) {
        return new Result<>("0", "成功", data);
    }

    /** 失败时清空载荷，避免把部分结果带给调用方。 */
    public static Result<Void> failure(ErrorCode error) {
        return new Result<>(error.code(), error.message(), null);
    }
}
