package com.jeff.bis.system.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 系统管理模块装配。
 */
@Configuration
@EnableConfigurationProperties(SystemAdminProperties.class)
public class SystemModuleConfig {

    /**
     * 系统管理模块的表全部与医院无关：用户的授权医院由 {@code SYS_USER_HOSPITAL} 表达，
     * 这张关系表本身是全局表（否则无法算出自己的范围）。
     *
     * <p>数据范围登记必须完整：漏登记的表执行 SQL 时会直接报错
     * （见 {@link com.jeff.bis.framework.mybatis.HospitalScopeTableRegistry}）。
     */
    @Bean
    public HospitalScopeContributor systemHospitalScopeContributor() {
        return registry -> registry.registerGlobal(
                "SYS_USER",
                "SYS_ROLE",
                "SYS_PERMISSION",
                "SYS_ROLE_PERMISSION",
                "SYS_USER_ROLE",
                "SYS_USER_HOSPITAL",
                "SYS_ROLE_ORG",
                "SYS_AUDIT_LOG",
                "SYS_USER_PASSWORD_HISTORY",
                "SYS_DICT_TYPE",
                "SYS_DICT_DATA",
                "SYS_JOB",
                "SYS_JOB_LOG",
                "BIS_SCHEMA_VERSION");
    }
}
