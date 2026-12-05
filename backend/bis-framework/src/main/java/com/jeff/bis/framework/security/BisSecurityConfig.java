package com.jeff.bis.framework.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * Spring Security 配置骨架。
 *
 * <p>本类只提供可扩展的骨架：密码编码器、默认拒绝的授权规则、401/403 的 JSON 响应、会话安全上下文仓库。
 * 具体登录逻辑、RBAC 权限码校验、失败锁定与管理员初始化由系统管理模块实现：
 * 登录接口需加入 {@code bis.security.permit-paths}，用户查询需提供 {@code UserDetailsService}，
 * 权限校验使用 {@code @PreAuthorize}（已启用方法安全）。
 *
 * <p>业务模块如需在过滤链上追加过滤器，实现 {@link BisSecurityFilterRegistrar} 并注册为 Bean 即可。
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({BisSecurityProperties.class, PasswordPolicyProperties.class})
public class BisSecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 安全上下文存 HTTP 会话（由 Spring Session 落 Redis）；登录接口显式调用 {@code saveContext} 建立会话。
     */
    @Bean
    public SecurityContextRepository bisSecurityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain bisSecurityFilterChain(HttpSecurity http,
                                                      BisSecurityProperties properties,
                                                      JsonAuthenticationEntryPoint authenticationEntryPoint,
                                                      JsonAccessDeniedHandler accessDeniedHandler,
                                                      SecurityContextRepository securityContextRepository,
                                                      ObjectProvider<BisSecurityFilterRegistrar> registrars) throws Exception {
        http
                .csrf(csrf -> {
                    if (!properties.isCsrfEnabled()) {
                        csrf.disable();
                    }
                })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                // 登录、登出由系统管理模块以 JSON 接口实现，不使用框架默认的表单登录与 /logout
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(registry -> registry
                        .requestMatchers(properties.getPermitPaths().toArray(new String[0])).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        for (BisSecurityFilterRegistrar registrar : registrars.orderedStream().toList()) {
            registrar.register(http);
        }
        return http.build();
    }
}
