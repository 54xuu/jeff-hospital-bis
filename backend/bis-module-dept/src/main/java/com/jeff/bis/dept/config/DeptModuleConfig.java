package com.jeff.bis.dept.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 科室模块装配：登记科室表的数据范围。
 */
@Configuration
public class DeptModuleConfig {

    /**
     * 科室表按 {@code HOSPITAL_ID} 隔离。
     */
    @Bean
    public HospitalScopeContributor deptHospitalScopeContributor() {
        return registry -> registry.registerIsolated("DEPT", "HOSPITAL_ID");
    }
}
