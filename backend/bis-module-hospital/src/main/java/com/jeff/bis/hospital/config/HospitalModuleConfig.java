package com.jeff.bis.hospital.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 医院模块装配：登记医院与院区的数据范围。
 */
@Configuration
public class HospitalModuleConfig {

    /**
     * 院区表按自身主键隔离：院区管理员只能看到、只能改自己授权的院区。
     *
     * <p>{@code HOSPITAL_ORG} 是顶层医院表，不随院区隔离，登记为全局表。
     */
    @Bean
    public HospitalScopeContributor hospitalHospitalScopeContributor() {
        return registry -> {
            registry.registerIsolated("HOSPITAL", "ID");
            registry.registerGlobal("HOSPITAL_ORG");
        };
    }
}
