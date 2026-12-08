package com.jeff.bis.flow.config;

import com.jeff.bis.framework.mybatis.HospitalScopeContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 流程模块装配：实例与任务按医院隔离，定义与节点是全局配置。
 */
@Configuration
public class FlowModuleConfig {

    @Bean
    public HospitalScopeContributor flowHospitalScopeContributor() {
        return registry -> {
            registry.registerIsolatedWithDept("WF_INSTANCE", "HOSPITAL_ID", "DEPT_ID");
            registry.registerIsolatedWithDept("WF_TASK", "HOSPITAL_ID", "DEPT_ID");
            registry.registerGlobal("WF_DEFINITION", "WF_NODE");
        };
    }
}
