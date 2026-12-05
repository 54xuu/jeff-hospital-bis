package com.jeff.bis.system.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 系统管理模块装配。
 */
@Configuration
@EnableConfigurationProperties(SystemAdminProperties.class)
public class SystemModuleConfig {
}
