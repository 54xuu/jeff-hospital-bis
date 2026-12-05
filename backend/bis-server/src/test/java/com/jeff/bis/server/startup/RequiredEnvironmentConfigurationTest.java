package com.jeff.bis.server.startup;

import com.jeff.bis.BisServerApplication;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 必需环境变量校验单元测试：存储类型决定是否需要 Redis 口令，取值与配置档必须匹配。
 */
class RequiredEnvironmentConfigurationTest {

    private static final String REDIS_PASSWORD = "spring.data.redis.password";

    @Test
    void defaultStoreTypeRequiresRedisPassword() {
        MockEnvironment environment = baseEnvironment();

        assertProblem(environment, "BIS_REDIS_PASSWORD");
    }

    @Test
    void redisModeStartsWhenAllCredentialsPresent() {
        MockEnvironment environment = baseEnvironment();
        environment.setProperty("bis.store.type", "redis");
        environment.setProperty(REDIS_PASSWORD, "x");

        assertThatCode(() -> RequiredEnvironmentConfiguration.validate(environment)).doesNotThrowAnyException();
    }

    @Test
    void storeTypeIgnoresCaseAndSurroundingWhitespace() {
        MockEnvironment environment = baseEnvironment();
        environment.setProperty("bis.store.type", " Memory ");
        environment.setActiveProfiles(BisServerApplication.STORE_MEMORY_PROFILE);

        assertThatCode(() -> RequiredEnvironmentConfiguration.validate(environment)).doesNotThrowAnyException();
    }

    @Test
    void memoryModeNeedsNoRedisConfiguration() {
        MockEnvironment environment = baseEnvironment();
        environment.setProperty("bis.store.type", "memory");
        environment.setActiveProfiles(BisServerApplication.STORE_MEMORY_PROFILE);

        assertThatCode(() -> RequiredEnvironmentConfiguration.validate(environment)).doesNotThrowAnyException();
    }

    @Test
    void memoryModeWithoutProfileFailsWithHint() {
        MockEnvironment environment = baseEnvironment();
        environment.setProperty("bis.store.type", "memory");
        environment.setActiveProfiles("network");

        // 只改配置项而不走环境变量时，Redis 自动配置不会被排除，必须提示正确开启方式
        assertProblem(environment, "BIS_STORE_TYPE=memory");
    }

    @Test
    void unsupportedStoreTypeIsRejected() {
        MockEnvironment environment = baseEnvironment();
        environment.setProperty("bis.store.type", "mysql");

        assertProblem(environment, "只能是 redis 或 memory");
    }

    @Test
    void migrationDisabledDoesNotRequireMigrationPassword() {
        MockEnvironment environment = baseEnvironment();
        environment.setProperty("bis.migration.enabled", "false");
        environment.setProperty("bis.store.type", "memory");
        environment.setActiveProfiles(BisServerApplication.STORE_MEMORY_PROFILE);
        environment.setProperty("bis.migration.password", "");

        assertThatCode(() -> RequiredEnvironmentConfiguration.validate(environment)).doesNotThrowAnyException();
    }

    private static MockEnvironment baseEnvironment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("spring.datasource.username", "BIS_APP");
        environment.setProperty("spring.datasource.password", "x");
        environment.setProperty("bis.migration.enabled", "true");
        environment.setProperty("bis.migration.username", "BIS_MIG");
        environment.setProperty("bis.migration.password", "x");
        return environment;
    }

    private static void assertProblem(MockEnvironment environment, String fragment) {
        assertThatThrownBy(() -> RequiredEnvironmentConfiguration.validate(environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("启动失败")
                .hasMessageContaining(fragment);
    }
}
