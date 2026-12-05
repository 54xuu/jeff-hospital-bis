package com.jeff.bis.lab.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 检验示例模块装配：三张表都按医院隔离。
 */
@Configuration
public class LabModuleConfig {

    @Bean
    public HospitalScopeContributor labHospitalScopeContributor() {
        return registry -> {
            registry.registerIsolated("LAB_APPLY", "HOSPITAL_ID");
            registry.registerIsolated("LAB_REPORT", "HOSPITAL_ID");
            registry.registerGlobal("LAB_REPORT_ITEM");
        };
    }
}
