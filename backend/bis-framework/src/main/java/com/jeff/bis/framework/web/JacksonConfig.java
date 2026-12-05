package com.jeff.bis.framework.web;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * JSON 序列化约定。
 *
 * <p>包装类型 {@link Long} 统一序列化为字符串，避免雪花 ID 在前端丢失精度。
 * 基本类型 {@code long}（如分页 total、计数）保持数字，因此框架约定：
 * 主键与可能超过 2^53 的字段用 {@code Long}，计数与金额类字段用基本类型。
 */
@Configuration
public class JacksonConfig {

    @Bean
    public JsonMapperBuilderCustomizer longToStringJsonMapperBuilderCustomizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("bis-long-to-string");
            module.addSerializer(Long.class, ToStringSerializer.instance);
            builder.addModule(module);
        };
    }
}
