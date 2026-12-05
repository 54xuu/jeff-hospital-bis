package com.jeff.bis.hospital.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 医院模块装配：登记医院表的数据范围。
 */
@Configuration
public class HospitalModuleConfig {

    /**
     * 医院表按自身主键隔离：院区管理员只能看到、只能改自己授权的医院。
     */
    @Bean
    public HospitalScopeContributor hospitalHospitalScopeContributor() {
        return registry -> registry.registerIsolated("HOSPITAL", "ID");
    }
}
