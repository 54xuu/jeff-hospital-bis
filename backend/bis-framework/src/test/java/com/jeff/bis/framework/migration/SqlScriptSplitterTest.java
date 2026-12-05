package com.jeff.bis.framework.migration;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 迁移脚本切分器单元测试：普通语句按分号切分，PL/SQL 块整体保留。
 */
class SqlScriptSplitterTest {

    @Test
    void splitsSimpleStatements() {
        List<String> statements = SqlScriptSplitter.split("""
                -- 注释
                CREATE TABLE A (ID INT);
                COMMENT ON TABLE A IS '含;分号;的注释'; -- 行尾注释
                CREATE INDEX IDX_A ON A (ID);
                """);

        assertThat(statements).hasSize(3);
        assertThat(statements.get(0)).isEqualTo("CREATE TABLE A (ID INT)");
        assertThat(statements.get(1)).isEqualTo("COMMENT ON TABLE A IS '含;分号;的注释'");
        assertThat(statements.get(2)).isEqualTo("CREATE INDEX IDX_A ON A (ID)");
    }

    @Test
    void keepsAnonymousBlockWithLoopAndIfIntact() {
        String script = """
                DECLARE
                  v_cnt INT;
                BEGIN
                  FOR r IN (SELECT 'A' AS OLD_NAME FROM DUAL UNION ALL SELECT 'B' FROM DUAL) LOOP
                    SELECT COUNT(*) INTO v_cnt FROM ALL_TABLES WHERE TABLE_NAME = r.OLD_NAME;
                    IF v_cnt > 0 THEN
                      EXECUTE IMMEDIATE 'ALTER TABLE ' || r.OLD_NAME || ' RENAME TO X';
                    END IF;
                  END LOOP;
                END;
                /
                SELECT 1 FROM DUAL;
                """;

        List<String> statements = SqlScriptSplitter.split(script);

        assertThat(statements).hasSize(2);
        assertThat(statements.get(0)).startsWith("DECLARE").endsWith("END").doesNotEndWith("END;");
        assertThat(statements.get(0)).contains("IF v_cnt > 0 THEN").contains("END IF;").contains("END LOOP;");
        assertThat(statements.get(1)).isEqualTo("SELECT 1 FROM DUAL");
    }

    @Test
    void commentOnlyScriptYieldsNoStatements() {
        assertThat(SqlScriptSplitter.split("-- 只有注释\n/* 块注释 */\n/\n")).isEmpty();
    }

    @Test
    void blockTerminatorRightAfterEndIsDropped() {
        List<String> statements = SqlScriptSplitter.split("BEGIN\n  NULL;\nEND;/\nSELECT 1 FROM DUAL;");

        assertThat(statements).hasSize(2);
        assertThat(statements.get(0)).isEqualTo("BEGIN\n  NULL;\nEND");
        assertThat(statements.get(1)).isEqualTo("SELECT 1 FROM DUAL");
    }

    @Test
    void divisionOperatorIsKept() {
        List<String> statements = SqlScriptSplitter.split("SELECT 10 / 4 FROM DUAL;");

        assertThat(statements).containsExactly("SELECT 10 / 4 FROM DUAL");
    }

    @Test
    void commentInsideBlockIsDropped() {
        List<String> statements = SqlScriptSplitter.split(
                "BEGIN\n  -- ASCII comment only\n  NULL;\nEND;\n/");

        assertThat(statements).hasSize(1);
        assertThat(statements.get(0)).doesNotContain("comment").contains("NULL;");
    }
}
