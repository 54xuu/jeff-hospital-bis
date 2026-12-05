package com.jeff.bis.framework.mybatis;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 医院数据范围表登记单元测试：隔离表、全局表与未登记表的判定。
 */
class HospitalScopeTableRegistryTest {

    private final HospitalScopeTableRegistry registry = new HospitalScopeTableRegistry();

    @Test
    void isolatedTableReturnsScopeColumn() {
        registry.registerIsolated("dept", "hospital_id");

        assertThat(registry.scopeColumn("DEPT")).isEqualTo("HOSPITAL_ID");
        assertThat(registry.scopeColumn("\"dept\"")).isEqualTo("HOSPITAL_ID");
    }

    @Test
    void globalTableReturnsNullColumn() {
        registry.registerGlobal("sys_user", "SYS_ROLE");

        assertThat(registry.scopeColumn("SYS_USER")).isNull();
        assertThat(registry.scopeColumn("sys_role")).isNull();
    }

    @Test
    void unregisteredTableFailsLoudly() {
        assertThatThrownBy(() -> registry.scopeColumn("NEW_TABLE"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("数据范围未登记")
                .hasMessageContaining("NEW_TABLE");
    }

    @Test
    void registryReportsContents() {
        registry.registerIsolated("HOSPITAL", "id");
        registry.registerIsolated("PATIENT", "hospital_id");
        registry.registerGlobal("SYS_USER");

        assertThat(registry.isolatedTables()).containsExactly(
                Map.entry("HOSPITAL", "ID"), Map.entry("PATIENT", "HOSPITAL_ID"));
        assertThat(registry.globalTables()).containsExactly("SYS_USER");
        assertThat(registry.describeIsolated()).contains("HOSPITAL(ID)", "PATIENT(HOSPITAL_ID)");
        assertThat(registry.isRegistered("sys_user")).isTrue();
        assertThat(registry.isRegistered("UNKNOWN")).isFalse();
    }
}
