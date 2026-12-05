package com.jeff.bis.framework.store;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.session.autoconfigure.SessionProperties;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.MapSession;
import org.springframework.session.SessionRepository;
import org.springframework.session.config.annotation.web.http.EnableSpringHttpSession;

import java.time.Duration;

/**
 * 内存模式（{@code BIS_STORE_TYPE=memory}）的会话装配：进程内会话仓库 + Spring Session 过滤器。
 *
 * <p>Redis 模式下会话过滤器由 Spring Session Data Redis 的自动配置提供；内存模式没有对应的自动配置，
 * 必须用 {@link EnableSpringHttpSession} 显式引入。缺少它时 Spring Boot 不会注册 {@code SessionRepositoryFilter}，
 * 请求会退回 Web 容器自己的会话：登录照样可用，但会话仓库形同虚设，
 * {@code spring.session.timeout} 不生效，在线会话登记也查不到任何会话。
 *
 * <p>Cookie 名与属性、会话超时沿用 {@code server.servlet.session.*} 与 {@code spring.session.timeout}，
 * 与 Redis 模式完全一致。
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(name = "bis.store.type", havingValue = BisStoreProperties.MEMORY)
@EnableSpringHttpSession
public class MemorySessionConfig {

    /**
     * 进程内会话仓库；超时时长沿用 {@code spring.session.timeout}（未设置时取
     * {@code server.servlet.session.timeout}），与 Redis 模式取同一个环境变量 {@code BIS_SESSION_TIMEOUT}。
     */
    @Bean
    public SessionRepository<MapSession> inMemorySessionRepository(SessionProperties sessionProperties,
                                                                   ServerProperties serverProperties,
                                                                   BisStoreProperties storeProperties) {
        Duration timeout = sessionProperties.determineTimeout(
                () -> serverProperties.getServlet().getSession().getTimeout());
        return new InMemorySessionRepository(timeout, storeProperties.getMaxEntries());
    }
}
