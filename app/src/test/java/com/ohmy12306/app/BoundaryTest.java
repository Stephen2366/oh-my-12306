package com.ohmy12306.app;

import com.ohmy12306.ticket.api.TicketModule;
import com.ohmy12306.ticket.internal.IllegalClient;
import com.ohmy12306.user.api.LeakyApi;
import com.ohmy12306.user.api.UserModule;
import com.ohmy12306.user.internal.PrivateService;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * ArchUnit 从编译后的 class 文件读取类型引用，连泛型返回值也能检查。
 * ★ 把检查放在依赖所有业务域的 app，才能发现有人给 ticket 补了 user 依赖后越界调用的情况。
 */
class BoundaryTest {
    private static final String ROOT = "com.ohmy12306.";
    private static final String[] DOMAINS = {ROOT + "user..", ROOT + "ticket.."};

    /** 域外只能依赖公开 API，域内公开签名也不能携带实现。 */
    private ArchRule internal(String domain) {
        return noClasses().that().resideOutsideOfPackage(ROOT + domain + ".internal..")
                .should().dependOnClassesThat().resideInAPackage(ROOT + domain + ".internal..");
    }

    /** 业务代码统一通过 Mapper，禁止直接拿连接或通过 Spring JDBC 访问表。 */
    private final ArchRule jdbc = noClasses().that().resideInAnyPackage(DOMAINS)
            .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "javax.sql..", "org.springframework.jdbc..");

    /** 生产扫描排除违规样例，且必须实际加载两个域。 */
    @Test
    void production() {
        var classes = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.ohmy12306");
        assertThat(classes.contain(UserModule.class) && classes.contain(TicketModule.class)).isTrue();
        internal("user").check(classes);
        internal("ticket").check(classes);
        jdbc.check(classes);
        noClasses().that().resideInAPackage(ROOT + "common..").should().dependOnClassesThat()
                .resideInAnyPackage(ROOT + "app..", ROOT + "user..", ROOT + "ticket..", "com.ohmy12306").check(classes);
        noClasses().that().resideInAnyPackage(DOMAINS).should().dependOnClassesThat()
                .resideInAnyPackage(ROOT + "app..", "com.ohmy12306").check(classes);
    }

    /** 同一规则对反例必须产生具体诊断。 */
    @Test
    void rejectsViolations() {
        var fixtures = new ClassFileImporter().importClasses(IllegalClient.class, LeakyApi.class, PrivateService.class);
        assertThat(internal("user").evaluate(fixtures).getFailureReport().toString())
                .contains("IllegalClient", "LeakyApi", "PrivateService");
        assertThat(jdbc.evaluate(fixtures).getFailureReport().toString()).contains("IllegalClient", "java.sql.Connection");
    }
}
