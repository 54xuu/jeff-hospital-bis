package com.jeff.bis.framework.store;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.session.autoconfigure.SessionAutoConfiguration;
import org.springframework.boot.session.autoconfigure.SessionProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.context.annotation.UserConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.MapSessionRepository;
import org.springframework.session.web.http.SessionRepositoryFilter;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 内存模式会话装配单元测试：必须同时存在 Spring Session 过滤器与进程内会话仓库，且过滤器使用该仓库。
 *
 * <p>缺少过滤器时 Boot 会退回 Web 容器自己的会话，登录照样可用，因此这个问题只能靠断言发现。
 */
class MemorySessionConfigTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withPropertyValues("bis.store.type=memory")
            .withConfiguration(UserConfigurations.of(MemorySessionConfig.class, Support.class));

    @Test
    void memoryModeRegistersSpringSessionFilterBackedByInMemoryRepository() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(SessionRepositoryFilter.class);
            assertThat(context).hasSingleBean(InMemorySessionRepository.class);

            SessionRepositoryFilter<?> filter = context.getBean(SessionRepositoryFilter.class);
            assertThat(ReflectionTestUtils.getField(filter, "sessionRepository"))
                    .isSameAs(context.getBean(InMemorySessionRepository.class));
        });
    }

    @Test
    void bootRegistersTheFilterWithTheServletContainer() {
        // 与生产装配一致：内存配置 + Boot 的会话自动配置，过滤器必须被注册到 Web 容器
        new WebApplicationContextRunner()
                .withPropertyValues("bis.store.type=memory")
                .withConfiguration(UserConfigurations.of(MemorySessionConfig.class, Support.class))
                .withConfiguration(AutoConfigurations.of(SessionAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean("sessionRepositoryFilterRegistration");
                    assertThat(context).hasSingleBean(InMemorySessionRepository.class);
                    // Boot 自带的不过期仓库不得同时存在
                    assertThat(context).doesNotHaveBean(MapSessionRepository.class);
                });
    }

    @Test
    void repositoryTimeoutFollowsSpringSessionTimeout() {
        runner.withPropertyValues("spring.session.timeout=5m").run(context -> {
            InMemorySessionRepository repository = context.getBean(InMemorySessionRepository.class);

            assertThat(repository.createSession().getMaxInactiveInterval())
                    .isEqualTo(Duration.ofMinutes(5));
        });
    }

    @Test
    void repositoryTimeoutFallsBackToServerSessionTimeout() {
        runner.withPropertyValues("server.servlet.session.timeout=2m").run(context -> {
            InMemorySessionRepository repository = context.getBean(InMemorySessionRepository.class);

            assertThat(repository.createSession().getMaxInactiveInterval())
                    .isEqualTo(Duration.ofMinutes(2));
        });
    }

    @Test
    void redisModeDoesNotCreateMemorySessionInfrastructure() {
        runner.withPropertyValues("bis.store.type=redis").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(SessionRepositoryFilter.class);
            assertThat(context).doesNotHaveBean(InMemorySessionRepository.class);
        });
    }

    @Test
    void nonWebApplicationDoesNotCreateMemorySessionInfrastructure() {
        new ApplicationContextRunner()
                .withPropertyValues("bis.store.type=memory")
                .withConfiguration(UserConfigurations.of(MemorySessionConfig.class, Support.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SessionRepositoryFilter.class);
                });
    }

    @Test
    void withoutSpringHttpSessionBootRegistersNoSessionFilter() {
        // 复现修复前的状态：只声明会话仓库，不引入 Spring Session 过滤器时，
        // Boot 的 SessionRepositoryFilterConfiguration 不会注册任何过滤器
        new WebApplicationContextRunner()
                .withPropertyValues("bis.store.type=memory")
                .withConfiguration(UserConfigurations.of(RepositoryOnly.class, Support.class))
                .withConfiguration(AutoConfigurations.of(SessionAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SessionRepositoryFilter.class);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties({ SessionProperties.class, ServerProperties.class, BisStoreProperties.class })
    static class Support {
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnProperty(name = "bis.store.type", havingValue = BisStoreProperties.MEMORY)
    static class RepositoryOnly {

        @Bean
        InMemorySessionRepository repository(BisStoreProperties properties) {
            return new InMemorySessionRepository(Duration.ofMinutes(30), properties.getMaxEntries());
        }
    }
}
