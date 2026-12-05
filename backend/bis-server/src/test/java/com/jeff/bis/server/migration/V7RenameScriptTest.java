package com.jeff.bis.server.migration;

import com.jeff.bis.framework.migration.SqlScriptSplitter;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V7 改名脚本的结构测试：三个匿名块必须被切分器整体保留，且每个块保持可重入的写法。
 */
class V7RenameScriptTest {

    private static final String RESOURCE = "/db/migration/dm/V7__rename_business_tables.sql";

    @Test
    void scriptIsSplitIntoThreeIntactBlocks() throws IOException {
        List<String> statements = SqlScriptSplitter.split(readScript());

        assertThat(statements).hasSize(3);
        for (String statement : statements) {
            assertThat(statement).startsWith("DECLARE").endsWith("END");
            // 每个块：先按当前模式查旧名是否存在，存在才改名，失败重启后可从断点继续
            assertThat(statement).contains("SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA')")
                    .contains("IF v_cnt > 0 THEN")
                    .contains("END IF;")
                    .contains("END LOOP;");
        }
        assertThat(statements.get(0)).contains(" RENAME TO ' || r.NEW_NAME").contains("'BIS_HOSPITAL'")
                .contains("'HOSPITAL'").contains("'BIS_PATIENT'").contains("'PATIENT'");
        assertThat(statements.get(1)).contains("ALL_INDEXES").contains("'ALTER INDEX '");
        assertThat(statements.get(2)).contains("ALL_CONSTRAINTS").contains("' RENAME CONSTRAINT '")
                .contains("r.TABLE_NAME");
    }

    @Test
    void scriptHasNoHardCodedSchemaName() throws IOException {
        // 脚本必须可在测试模式（如 BIS_IT）上重放，不能写死模式名
        assertThat(readScript()).doesNotContain("BIS.HOSPITAL").doesNotContain("BIS.BIS_")
                .doesNotContain("SCHEMA BIS");
    }

    private static String readScript() throws IOException {
        try (InputStream input = V7RenameScriptTest.class.getResourceAsStream(RESOURCE)) {
            assertThat(input).as("找不到迁移脚本 %s", RESOURCE).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
