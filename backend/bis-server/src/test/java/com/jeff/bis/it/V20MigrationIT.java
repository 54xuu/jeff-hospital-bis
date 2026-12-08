package com.jeff.bis.it;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V20 迁移的达梦集成测试：在测试模式 {@link DmTestSchema#SCHEMA} 上校验结构与种子数据。
 *
 * <p>覆盖：医院层级表、院区挂医院、角色机构绑定、三张业务表的科室列、权限码与科室数据。
 * 只读断言，不修改任何数据；其他用例插入的数据不影响本类断言（按固定 ID 精确查询）。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=${BIS_IT_JDBC_URL}",
        "spring.datasource.password=${BIS_APP_PASSWORD}",
        "bis.migration.url=${BIS_IT_JDBC_URL}",
        "bis.migration.password=${BIS_MIG_PASSWORD}",
        "bis.store.type=memory",
        "bis.admin.username=",
        "bis.admin.password="
})
@ActiveProfiles({"network", "store-memory"})
class V20MigrationIT {

    private static final long ORG_ID = 900000000000001001L;
    private static final long CAMPUS_MAIN = 900000000000001101L;
    private static final long CAMPUS_SOUTH = 900000000000001102L;

    static {
        // 只拼接连接串（不连库）：上下文的 datasource.url 引用该属性，必须早于上下文创建
        System.setProperty("BIS_IT_JDBC_URL", DmTestSchema.jdbcUrl());
    }

    @Test
    @DisplayName("医院层级：市第一人民医院唯一且启用")
    void hospitalOrgSeeded() throws SQLException {
        assertThat(count("SELECT COUNT(*) FROM HOSPITAL_ORG WHERE DELETED = 0 AND STATUS = 1")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM HOSPITAL_ORG WHERE ID = " + ORG_ID
                + " AND CODE = 'SYY' AND DELETED = 0")).isEqualTo(1);
    }

    @Test
    @DisplayName("两个院区都挂到该医院，且表结构含 ORG_ID 列")
    void campusesBelongToOrg() throws SQLException {
        assertThat(columnExists("HOSPITAL", "ORG_ID")).isTrue();
        assertThat(count("SELECT COUNT(*) FROM HOSPITAL WHERE DELETED = 0 AND ORG_ID = " + ORG_ID))
                .isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM HOSPITAL WHERE DELETED = 0 AND ID = " + CAMPUS_MAIN))
                .isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM HOSPITAL WHERE DELETED = 0 AND ID = " + CAMPUS_SOUTH))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("科室数据覆盖两个院区且不少于 12 条")
    void deptsSeededForBothCampuses() throws SQLException {
        assertThat(count("SELECT COUNT(*) FROM DEPT WHERE DELETED = 0")).isGreaterThanOrEqualTo(12);
        assertThat(count("SELECT COUNT(*) FROM DEPT WHERE DELETED = 0 AND HOSPITAL_ID = " + CAMPUS_MAIN))
                .isGreaterThanOrEqualTo(6);
        assertThat(count("SELECT COUNT(*) FROM DEPT WHERE DELETED = 0 AND HOSPITAL_ID = " + CAMPUS_SOUTH))
                .isGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("非超管角色都绑定了医院机构")
    void rolesBoundToOrg() throws SQLException {
        long unbound = count("SELECT COUNT(*) FROM SYS_ROLE r WHERE r.DELETED = 0 AND r.CODE <> 'super_admin'"
                + " AND NOT EXISTS (SELECT 1 FROM SYS_ROLE_ORG ro WHERE ro.ROLE_ID = r.ID)");
        assertThat(unbound).isZero();
    }

    @Test
    @DisplayName("患者与流程表都有科室列，用于科室级数据权限")
    void businessTablesHaveDeptColumn() throws SQLException {
        assertThat(columnExists("PATIENT", "DEPT_ID")).isTrue();
        assertThat(columnExists("WF_INSTANCE", "DEPT_ID")).isTrue();
        assertThat(columnExists("WF_TASK", "DEPT_ID")).isTrue();
    }

    @Test
    @DisplayName("角色数据范围权限码已入库")
    void roleOrgPermissionSeeded() throws SQLException {
        assertThat(count("SELECT COUNT(*) FROM SYS_PERMISSION WHERE CODE = 'system:role:org'")).isEqualTo(1);
    }

    // ---------- 辅助方法 ----------

    private static long count(String sql) throws SQLException {
        try (Connection connection = DmTestSchema.open();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }

    private static boolean columnExists(String table, String column) throws SQLException {
        String sql = "SELECT COUNT(*) FROM ALL_TAB_COLUMNS"
                + " WHERE OWNER = SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA')"
                + " AND TABLE_NAME = '" + table + "' AND COLUMN_NAME = '" + column + "'";
        return count(sql) > 0;
    }
}
