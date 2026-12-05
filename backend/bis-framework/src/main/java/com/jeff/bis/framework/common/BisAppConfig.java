package com.jeff.bis.framework.common;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 注册应用标识配置（{@code bis.app.key}）。
 */
@Configuration
@EnableConfigurationProperties(BisAppProperties.class)
public class BisAppConfig {
}
