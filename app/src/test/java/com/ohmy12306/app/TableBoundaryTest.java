package com.ohmy12306.app;

import com.baomidou.mybatisplus.annotation.TableName;
import org.apache.ibatis.annotations.*;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Java 依赖检查无法看到表名。对两个业务模块编译后的固定表映射和 SQL 做补充检查。 */
class TableBoundaryTest {
    // 表名出现在这些位置。先去掉反引号、库名前缀和注释，避免把 user_id 等列名当成表。
    private static final Pattern TABLE = Pattern.compile(
            "(?i)\\b(?:from|join|update|into|using|table)\\s+(?:\\w+\\s*\\.\\s*)?(\\w+)");
    private static final Pattern SUBSTITUTION = Pattern.compile("\\$\\{");

    /** 从模块构建目录读实际产物，注解里的 Java 编译期字符串拼接已被展开。 */
    @Test
    void productionMappings() throws Exception {
        for (String domain : List.of("user", "ticket")) {
            Path root = Path.of("..", domain, "target", "classes");
            try (var paths = Files.walk(root)) {
                for (Path file : paths.filter(Files::isRegularFile).toList()) {
                    String name = root.relativize(file).toString().replace('\\', '/');
                    if (name.endsWith(".xml")) {
                        xml(domain, file);
                    } else if (name.endsWith(".class")) {
                        Class<?> type = Class.forName(name.replace('/', '.').replaceFirst("\\.class$", ""),
                                false, getClass().getClassLoader());
                        annotations(domain, type);
                    }
                }
            }
        }
    }

    /** 只提取映射内容，保留动态条件内的 SQL 文本。 */
    private void xml(String domain, Path file) throws IOException {
        String xml = Files.readString(file).replaceAll("(?s)<!--.*?-->", "");
        if (xml.contains("<mapper")) {
            check(domain, file.toString(), xml.replace("<![CDATA[", " ").replace("]]>", " ")
                    .replaceAll("<[/a-zA-Z!?][^>]*>", " "));
        }
    }

    /** 实体表名和 Mapper 注解可能分别绕过 XML，三条路径都检查。 */
    private void annotations(String domain, Class<?> type) {
        TableName mapping = type.getAnnotation(TableName.class);
        if (mapping != null) {
            check(domain, type.getName(), "FROM " + mapping.value());
        }
        for (var method : type.getDeclaredMethods()) {
            for (var annotation : method.getDeclaredAnnotations()) {
                String[] parts = switch (annotation) {
                    case Select a -> a.value();
                    case Update a -> a.value();
                    case Insert a -> a.value();
                    case Delete a -> a.value();
                    default -> null;
                };
                if (parts != null) {
                    check(domain, method.toString(), String.join(" ", parts));
                }
            }
        }
    }

    /** ★ 固定表名使归属在构建时可见。MyBatis 的 #{} 绑定值不会改变 SQL 结构。 */
    private void check(String domain, String source, String sql) {
        String normalized = sql.replace("`", "").replaceAll("(?s)/\\*.*?\\*/|--[^\\n]*", " ");
        if (SUBSTITUTION.matcher(normalized).find()) {
            throw new AssertionError(source + " 动态 SQL 标识符");
        }
        var matcher = TABLE.matcher(normalized);
        while (matcher.find()) {
            String table = matcher.group(1).toLowerCase(Locale.ROOT);
            if (!table.startsWith(domain + "_")) {
                throw new AssertionError(source + " 越界表 " + table);
            }
        }
    }

    /** 成对验证合法列名、跨域直查、带库名的联表与动态拼接。 */
    @Test
    void examples() {
        check("ticket", "local", "select user_id from ticket_seat where id = #{id}");
        for (String sql : List.of("select * from user_account",
                "select * from ticket_seat join `demo`.`user_account` on 1=1")) {
            assertThatThrownBy(() -> check("ticket", "SeatMapper", sql))
                    .isInstanceOf(AssertionError.class).hasMessageContaining("SeatMapper 越界表 user_account");
        }
        assertThatThrownBy(() -> check("ticket", "SeatMapper", "select * from ${table}"))
                .hasMessageContaining("SeatMapper 动态");
    }
}
