package com.ohmy12306.common;

/** 领域错误码和通用错误共用此契约。提示只允许放可公开的固定文案。 */
public interface ErrorCode {
    /** 供客户端分支判断的稳定标识。 */
    String code();

    /** 对用户可见，禁止拼接请求值和异常原文。 */
    String message();

    /** 由 Web 层统一转换成 HTTP 状态。 */
    ErrorCategory category();
}
