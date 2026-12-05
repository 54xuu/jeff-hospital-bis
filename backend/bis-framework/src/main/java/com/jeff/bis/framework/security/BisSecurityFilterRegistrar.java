package com.jeff.bis.framework.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;

/**
 * 安全过滤链扩展点：业务模块实现本接口并注册为 Bean，即可在框架安全过滤链上追加自定义过滤器。
 *
 * <p>框架只负责骨架（密码编码器、授权规则、401/403 JSON 响应），登录、RBAC、锁定等由系统管理模块实现；
 * 需要在过滤链上追加过滤器时通过本扩展点接入，避免业务模块另建安全过滤链。
 */
public interface BisSecurityFilterRegistrar {

    /**
     * 在框架安全过滤链上注册过滤器或追加配置。
     *
     * @param http 框架正在构建的 {@link HttpSecurity}
     */
    void register(HttpSecurity http) throws Exception;
}
