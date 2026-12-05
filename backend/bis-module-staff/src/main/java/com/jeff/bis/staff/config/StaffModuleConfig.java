package com.jeff.bis.staff.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 员工模块装配：登记员工表的数据范围。
 */
@Configuration
public class StaffModuleConfig {

    /**
     * 员工表按 {@code HOSPITAL_ID} 隔离：院区管理员只能看到、只能改本院员工。
     */
    @Bean
    public HospitalScopeContributor staffHospitalScopeContributor() {
        return registry -> registry.registerIsolated("STAFF", "HOSPITAL_ID");
    }
}
