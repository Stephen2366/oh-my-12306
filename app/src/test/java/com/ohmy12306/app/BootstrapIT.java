package com.ohmy12306.app;

import com.ohmy12306.Application;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 显式选择此组才启动真实依赖。每次使用脚本创建的空库，失败现场也不会污染正式库。 */
class BootstrapIT {
    /** 复用正式启动类，只覆盖测试库与迁移资源，命令行参数优先于本地配置。 */
    private ConfigurableApplicationContext start(String locations) {
        String db = System.getenv("FIXTURE_DB");
        if (db == null || !db.matches("fixture_[0-9a-f]{16}")) {
            throw new IllegalArgumentException("请通过 scripts/test-bootstrap.sh 创建隔离库");
        }
        return new SpringApplicationBuilder(Application.class).web(WebApplicationType.NONE)
                .run("--spring.config.additional-location=optional:file:../.env[.properties]",
                        "--spring.datasource.url=jdbc:mysql://127.0.0.1:13306/" + db
                                + "?connectionTimeZone=Asia/Shanghai&allowPublicKeyRetrieval=true&sslMode=DISABLED",
                        "--spring.flyway.locations=" + locations);
    }

    /** 先完成正常重启，再向同一测试库引入错误的第三版，防止失败记录干扰正常路径。 */
    @Test
    void migrateRestartAndFail() {
        String migrations = "classpath:fixture/migration";
        try (var first = start(migrations)) {
            var jdbc = first.getBean(JdbcTemplate.class);
            assertThat(jdbc.queryForList("SELECT label FROM fixture_template", String.class))
                    .containsExactly("seed");
            jdbc.update("INSERT INTO fixture_template(label) VALUES ('added')");
            try (var connection = first.getBean(RedisConnectionFactory.class).getConnection()) {
                assertThat(connection.ping()).isEqualTo("PONG");
            }
            verifyState(jdbc);
        }
        // 关闭第一个上下文再创建第二个，只有数据库保留状态，才能证明去重来自迁移历史。
        try (var second = start(migrations)) {
            verifyState(second.getBean(JdbcTemplate.class));
        }
        assertThatThrownBy(() -> start(migrations + ",classpath:fixture/broken"))
                .hasCauseInstanceOf(FlywayException.class)
                .hasStackTraceContaining("missing_column");
    }

    /** 同时核对版本、种子以及迁移后新增的业务记录。 */
    private void verifyState(JdbcTemplate jdbc) {
        assertThat(jdbc.queryForList("SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank",
                String.class)).containsExactly("1", "2");
        assertThat(jdbc.queryForList("SELECT label FROM fixture_template ORDER BY id", String.class))
                .containsExactly("seed", "added");
    }
}
