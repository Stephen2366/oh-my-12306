package com.ohmy12306.app;

import com.ohmy12306.common.BusinessException;
import com.ohmy12306.common.ErrorCode;
import com.ohmy12306.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static com.ohmy12306.common.ErrorCategory.*;

/** ★ MVC 在调用 Controller 前也会解析异常，拦截器抛出的业务错误沿用同一个出口。 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务码可以比 HTTP 类别更细，例如不同字段的唯一性冲突。 */
    @ExceptionHandler(BusinessException.class)
    ResponseEntity<Result<Void>> business(BusinessException ex) {
        return failure(ex.error());
    }

    /** 只描述失败阶段。Spring 的校验消息和转换异常可能包含被拒绝的原值。 */
    @ExceptionHandler({MethodArgumentNotValidException.class, ServletRequestBindingException.class,
            HttpMessageNotReadableException.class, TypeMismatchException.class,
            HandlerMethodValidationException.class})
    ResponseEntity<Result<Void>> invalid(Exception ex, HttpServletRequest request) {
        // 返回值违反约束是实现错误，不能要求客户端修改请求。
        if (ex instanceof HandlerMethodValidationException validation && validation.isForReturnValue()) {
            return unexpected(ex, request);
        }
        String message = switch (ex) {
            case HttpMessageNotReadableException ignored -> "请求体缺失或 JSON 格式错误";
            case ServletRequestBindingException ignored -> "必填参数缺失或绑定失败";
            case TypeMismatchException ignored -> "参数类型错误";
            default -> "参数校验失败";
        };
        return ResponseEntity.badRequest().body(new Result<>(INVALID_ARGUMENT.code(), message, null));
    }

    /** 未匹配到路由时，静态资源处理器也可能接管请求。 */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<Result<Void>> missing() {
        return failure(NOT_FOUND);
    }

    /** 区分路径不存在与方法不匹配。 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Result<Void>> method() {
        return failure(METHOD_NOT_ALLOWED);
    }

    /** 媒体类型不支持时尚未进入 JSON 解析。 */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<Result<Void>> media() {
        return failure(UNSUPPORTED_MEDIA_TYPE);
    }

    /** ★ 只记录路由模板和栈位置，直接打印 Throwable 会连同原始消息一起输出。 */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Result<Void>> unexpected(Exception ex, HttpServletRequest request) {
        var stack = ex.getStackTrace();
        LOG.error("{} {} INTERNAL_ERROR {} at {}", request.getMethod(),
                request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE),
                ex.getClass().getName(), stack.length == 0 ? null : stack[0]);
        return failure(INTERNAL_ERROR);
    }

    /** 在协议边界集中映射，枚举增加类别时编译器会提示补全。 */
    private ResponseEntity<Result<Void>> failure(ErrorCode error) {
        int status = switch (error.category()) {
            case INVALID_ARGUMENT -> 400;
            case UNAUTHENTICATED -> 401;
            case FORBIDDEN -> 403;
            case NOT_FOUND -> 404;
            case METHOD_NOT_ALLOWED -> 405;
            case CONFLICT -> 409;
            case UNSUPPORTED_MEDIA_TYPE -> 415;
            case INTERNAL_ERROR -> 500;
            case SERVICE_UNAVAILABLE -> 503;
        };
        return ResponseEntity.status(status).body(Result.failure(error));
    }
}
