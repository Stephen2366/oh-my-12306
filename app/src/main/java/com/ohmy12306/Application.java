package com.ohmy12306;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ★ 启动类放在公共根包，Spring 从这里向下扫描，才能发现不同 jar 里的业务组件。
 * MyBatis 同样从根包寻找标有 @Mapper 的数据访问接口，并为它们创建执行 SQL 的代理对象。
 */
@SpringBootApplication
public class Application {
    /** Web 服务和数据库迁移共用一个 Spring 上下文。 */
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
