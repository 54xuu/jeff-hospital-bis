package com.jeff.bis.framework.mybatis;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * <p>分页固定使用达梦方言（{@link DbType#DM}）；主键策略、逻辑删除等全局项在
 * {@code application.yaml} 的 {@code mybatis-plus.global-config.db-config} 中声明
 * （{@code id-type: assign_id}、{@code logic-delete-field: deleted}、0/1 取值）。
 * 框架不做任何自动建表或改表，结构变更只走受控迁移脚本。
 *
 * <p>拦截器顺序：先医院数据隔离、后分页。反过来的话分页会先把 SQL 包成
 * {@code SELECT * FROM ( ... ) TMP}，数据隔离再去解析就可能漏掉内层表的条件。
 */
@Configuration
public class MybatisPlusConfig {

    private static final Logger log = LoggerFactory.getLogger(MybatisPlusConfig.class);

    /**
     * 医院数据范围表登记：各模块贡献自己的表。
     */
    @Bean
    public HospitalScopeTableRegistry hospitalScopeTableRegistry(
            ObjectProvider<HospitalScopeContributor> contributors) {
        HospitalScopeTableRegistry registry = new HospitalScopeTableRegistry();
        contributors.orderedStream().forEach(contributor -> contributor.contribute(registry));
        log.info("医院数据范围登记：隔离表 {}；全局表 {} 张", registry.describeIsolated(),
                registry.globalTables().size());
        return registry;
    }

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(HospitalScopeTableRegistry scopeTables,
                                                         HospitalScopeProvider scopeProvider) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new HospitalDataPermissionInterceptor(scopeTables, scopeProvider));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.DM));
        return interceptor;
    }
}
