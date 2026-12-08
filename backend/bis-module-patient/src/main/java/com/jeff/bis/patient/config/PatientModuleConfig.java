package com.jeff.bis.patient.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 患者模块装配：登记患者表的数据范围。
 */
@Configuration
public class PatientModuleConfig {

    /**
     * 患者表按 {@code HOSPITAL_ID} 隔离，并支持科室级收窄（{@code DEPT_ID}）。
     */
    @Bean
    public HospitalScopeContributor patientHospitalScopeContributor() {
        return registry -> registry.registerIsolatedWithDept("PATIENT", "HOSPITAL_ID", "DEPT_ID");
    }
}
