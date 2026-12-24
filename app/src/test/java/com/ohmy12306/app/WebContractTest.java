package com.ohmy12306.app;

import com.ohmy12306.common.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static com.ohmy12306.common.ErrorCategory.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 测试专用入口经过真实 MVC 参数绑定、校验、拦截器和异常解析链。 */
@WebMvcTest(WebContractTest.Probe.class)
@Import({WebContractTest.Probe.class, WebContractTest.Config.class})
@ExtendWith(OutputCaptureExtension.class)
class WebContractTest {
    @Autowired MockMvc mvc;

    /** 只有明确标记为 ID 的字段做字符串转换。 */
    @Test
    void success() throws Exception {
        mvc.perform(get("/probe").param("n", "1")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"code":"0","message":"成功","data":{"id":"9007199254740993","count":1}}
                        """, org.springframework.test.json.JsonCompareMode.STRICT));
        mvc.perform(post("/probe").contentType("application/json").content("{\"name\":\"ok\"}"))
                .andExpect(content().json("""
                        {"code":"0","message":"成功","data":null}
                        """, org.springframework.test.json.JsonCompareMode.STRICT));
    }

    /** 业务细分码保留类别，认证失败与发生位置无关。 */
    @Test
    void categories() throws Exception {
        assertThat(check(get("/blocked"), 401, "UNAUTHENTICATED"))
                .isEqualTo(check(get("/error-case/UNAUTHENTICATED"), 401, "UNAUTHENTICATED"));
        check(get("/error-case/FORBIDDEN"), 403, "FORBIDDEN");
        check(get("/error-case/NOT_FOUND"), 404, "NOT_FOUND");
        check(get("/error-case/CONFLICT"), 409, "CONFLICT");
        check(get("/error-case/SERVICE_UNAVAILABLE"), 503, "SERVICE_UNAVAILABLE");
        check(get("/duplicate"), 409, "DUPLICATE");
        check(get("/missing"), 404, "NOT_FOUND");
        check(delete("/probe"), 405, "METHOD_NOT_ALLOWED");
        check(post("/probe").contentType("text/plain").content("x"), 415, "UNSUPPORTED_MEDIA_TYPE");
    }

    /** 每个失败路径都携带合成敏感值，校验提示与底层异常也故意包含原值。 */
    @Test
    void safeFailures(CapturedOutput output) throws Exception {
        check(get("/probe"), 400, "INVALID_ARGUMENT");
        check(get("/probe?n=0"), 400, "INVALID_ARGUMENT");
        check(get("/probe?n=private-phone"), 400, "INVALID_ARGUMENT");
        check(post("/probe").contentType("application/json").content("{private-json"), 400, "INVALID_ARGUMENT");
        check(post("/probe").contentType("application/json")
                .content("{\"name\":\" \",\"password\":\"private-password\"}"), 400, "INVALID_ARGUMENT");
        String body = check(get("/boom?accessToken=private-token").header("Authorization", "private-header"),
                500, "INTERNAL_ERROR");
        assertThat(body).contains("系统内部错误").doesNotContain("IllegalStateException", "com.ohmy12306", "stackTrace");
        assertThat(output.getAll()).contains("INTERNAL_ERROR").doesNotContain("private-", "accessToken=");
    }

    /** 同时校验 HTTP 状态和原始 JSON，缺失 data 也算失败。 */
    private String check(RequestBuilder request, int statusCode, String code) throws Exception {
        String body = mvc.perform(request).andExpect(status().is(statusCode))
                .andExpect(jsonPath("$.code").value(code)).andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(body).contains("\"data\":null").doesNotContain("private-");
        return body;
    }

    /** 模拟领域内的唯一性冲突。 */
    enum Detail implements ErrorCode {
        DUPLICATE;
        /** 保留领域标识。 */
        public String code() { return name(); }
        /** 固定安全文案。 */
        public String message() { return "记录已存在"; }
        /** 客户端按冲突处理。 */
        public ErrorCategory category() { return CONFLICT; }
    }

    /** 失败提示禁止直接取自校验器。 */
    record Input(@NotBlank(message = "private-rejected") String name, String password) {}
    /** 数量维持数值语义。 */
    record View(String id, int count) {}

    /** 全部探针在测试类路径内，打包后不可访问。 */
    @RestController
    static class Probe {
        /** 触发方法级约束。 */
        @GetMapping("/probe")
        Result<View> getValue(@RequestParam @Min(1) int n) {
            return Result.success(new View(Long.toString(9007199254740993L), n));
        }

        /** 触发请求体字段约束。 */
        @PostMapping(value = "/probe", consumes = "application/json")
        Result<Void> save(@Valid @RequestBody Input input) { return Result.success(null); }

        /** 模拟预期拒绝。 */
        @GetMapping("/error-case/{category}")
        void reject(@PathVariable ErrorCategory category) { throw new BusinessException(category); }

        /** 领域细分码。 */
        @GetMapping("/duplicate")
        void duplicate() { throw new BusinessException(Detail.DUPLICATE); }

        /** 模拟带敏感信息的底层异常。 */
        @GetMapping("/boom")
        void boom() { throw new IllegalStateException("private-hash private-id"); }

        /** 应在进入方法之前被拦截。 */
        @GetMapping("/blocked")
        void blocked() { throw new AssertionError(); }
    }

    /** 仅模拟认证拒绝，不引入实际登录逻辑。 */
    @TestConfiguration
    static class Config implements WebMvcConfigurer, HandlerInterceptor {
        /** 限定探针路径。 */
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(this).addPathPatterns("/blocked");
        }

        /** 与 Controller 抛出相同类型。 */
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            throw new BusinessException(UNAUTHENTICATED);
        }
    }
}
