package com.ohmy12306.app;

import com.ohmy12306.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 公开的启动状态探针，Redis 短暂故障不影响公开接口。 */
@RestController
public class HealthController {
    /** 容器成功完成应用初始化后才接受请求。 */
    @GetMapping("/health")
    public Result<Map<String, String>> health() {
        return Result.success(Map.of("status", "UP"));
    }
}
