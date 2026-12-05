package com.jeff.bis.server.startup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 必需环境变量校验：在 Bean 实例化之前执行，缺失时启动失败并给出中文提示。
 *
 * <p>仓库不提供任何真实口令默认值，口令只从环境变量注入：
 * {@code BIS_APP_PASSWORD}（应用运行账号）、{@code BIS_MIG_PASSWORD}（迁移账号，迁移开启时必需）、
 * {@code BIS_REDIS_PASSWORD}（Redis）。同时禁止以 SYSDBA 作为应用或迁移账号。
 */
@Configuration
public class RequiredEnvironmentConfiguration {

    private static final Logger log = LoggerFactory.getLogger(RequiredEnvironmentConfiguration.class);
    private static final String FORBIDDEN_ACCOUNT = "SYSDBA";

    @Bean
    static BeanFactoryPostProcessor bisRequiredEnvironmentValidator(Environment environment) {
        return beanFactory -> validate(environment);
    }

    static void validate(Environment environment) {
        List<String> problems = new ArrayList<>();
        checkCredential(environment, "spring.datasource.username", "spring.datasource.password",
                "应用运行账号", "BIS_APP_USER", "BIS_APP_PASSWORD", problems);
        checkCredential(environment, "spring.data.redis.username", "spring.data.redis.password",
                "Redis", null, "BIS_REDIS_PASSWORD", problems);

        boolean migrationEnabled = environment.getProperty("bis.migration.enabled", Boolean.class, true);
        if (migrationEnabled) {
            checkCredential(environment, "bis.migration.username", "bis.migration.password",
                    "迁移账号", "BIS_MIG_USER", "BIS_MIG_PASSWORD", problems);
        }

        if (!problems.isEmpty()) {
            String message = "启动失败：必需的配置缺失或不合法。" + String.join("；", problems)
                    + "。仓库不提供默认口令，请通过环境变量注入后重试。";
            log.error(message);
            throw new IllegalStateException(message);
        }
    }

    private static void checkCredential(Environment environment, String usernameKey, String passwordKey,
                                        String label, String usernameEnv, String passwordEnv, List<String> problems) {
        String username = environment.getProperty(usernameKey);
        String password = environment.getProperty(passwordKey);
        if (!StringUtils.hasText(password)) {
            problems.add("缺少" + label + "口令（" + passwordKey + "），请设置环境变量 " + passwordEnv);
        }
        if (usernameEnv != null && !StringUtils.hasText(username)) {
            problems.add("缺少" + label + "（" + usernameKey + "），请设置环境变量 " + usernameEnv);
        }
        if (usernameEnv != null && StringUtils.hasText(username)
                && FORBIDDEN_ACCOUNT.equalsIgnoreCase(username.trim())) {
            problems.add(label + "不得使用 SYSDBA（" + usernameKey + "），请使用独立账号");
        }
    }
}
