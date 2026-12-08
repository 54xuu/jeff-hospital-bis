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
     * 科室表按 {@code HOSPITAL_ID} 隔离，并支持科室级收窄（科室自身用主键 {@code ID}）。
     */
    @Bean
    public HospitalScopeContributor deptHospitalScopeContributor() {
        return registry -> registry.registerIsolatedWithDept("DEPT", "HOSPITAL_ID", "ID");
    }
}
