package com.jeff.bis.framework.migration;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 应用账号最小权限矩阵单元测试。
 */
class DatabaseMigratorTest {

    @Test
    void auditLogIsAppendOnly() {
        assertThat(DatabaseMigrator.privilegesFor("SYS_AUDIT_LOG")).containsExactly("INSERT", "SELECT");
    }

    @Test
    void schemaVersionIsReadOnly() {
        assertThat(DatabaseMigrator.privilegesFor("BIS_SCHEMA_VERSION")).containsExactly("SELECT");
    }

    @Test
    void otherTablesGetFullDml() {
        assertThat(DatabaseMigrator.privilegesFor("SYS_USER"))
                .containsExactly("DELETE", "INSERT", "SELECT", "UPDATE");
        assertThat(DatabaseMigrator.privilegesFor("PATIENT"))
                .containsExactly("DELETE", "INSERT", "SELECT", "UPDATE");
    }

    @Test
    void tableNameIsCaseInsensitive() {
        assertThat(DatabaseMigrator.privilegesFor("sys_audit_log")).containsExactly("INSERT", "SELECT");
        assertThat(DatabaseMigrator.privilegesFor("bis_schema_version")).containsExactly("SELECT");
    }

    @Test
    void matrixIsSortedAndUnique() {
        List<List<String>> rows = new ArrayList<>(DatabaseMigrator.TABLE_PRIVILEGES.values());
        rows.add(DatabaseMigrator.DEFAULT_PRIVILEGES);
        for (List<String> privileges : rows) {
            assertThat(privileges).isSorted().doesNotHaveDuplicates();
            assertThat(privileges).contains("SELECT");
        }
    }

    @Test
    void restrictedTablesNeverAllowUpdateOrDelete() {
        assertThat(DatabaseMigrator.privilegesFor("SYS_AUDIT_LOG")).doesNotContain("UPDATE", "DELETE");
        assertThat(DatabaseMigrator.privilegesFor("BIS_SCHEMA_VERSION"))
                .doesNotContain("UPDATE", "DELETE", "INSERT");
    }
}
