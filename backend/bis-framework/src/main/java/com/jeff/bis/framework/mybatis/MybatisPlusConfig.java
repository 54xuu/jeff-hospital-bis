package com.jeff.bis.framework.mybatis;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * <p>分页固定使用达梦方言（{@link DbType#DM}）；主键策略、逻辑删除等全局项在
 * {@code application.yaml} 的 {@code mybatis-plus.global-config.db-config} 中声明
 * （{@code id-type: assign_id}、{@code logic-delete-field: deleted}、0/1 取值）。
 * 框架不做任何自动建表或改表，结构变更只走受控迁移脚本。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.DM));
        return interceptor;
    }
}
