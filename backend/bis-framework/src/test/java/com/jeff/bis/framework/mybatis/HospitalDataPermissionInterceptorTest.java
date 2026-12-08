package com.jeff.bis.framework.mybatis;

import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 医院数据隔离拦截器单元测试：直接验证条件拼装，不依赖数据库。
 *
 * <p>覆盖：有/无 WHERE、别名、全局表、超管与无登录态、无授权医院、未登记表报错，以及
 * UPDATE / DELETE 的语句改写。
 */
class HospitalDataPermissionInterceptorTest {

    private static final String DEPT = "SELECT id FROM DEPT WHERE deleted = 0";
    private static final String ALIASED_DEPT = "SELECT d.id FROM DEPT d WHERE d.deleted = 0";

    private final HospitalScopeTableRegistry registry = new HospitalScopeTableRegistry();
    private HospitalDataPermissionInterceptor interceptor;

    @BeforeEach
    void setUp() {
        registry.registerIsolated("DEPT", "HOSPITAL_ID");
        registry.registerIsolated("HOSPITAL", "ID");
        registry.registerIsolatedWithDept("PATIENT", "HOSPITAL_ID", "DEPT_ID");
        registry.registerGlobal("SYS_USER");
        interceptor = interceptorFor(List.of(11L, 22L));
    }

    @Test
    void selectWithWhereGetsHospitalCondition() throws Exception {
        PlainSelect select = plainSelect(DEPT);

        interceptor.setWhere(select, "test");

        assertThat(select.getWhere().toString())
                .contains("deleted = 0")
                .contains("HOSPITAL_ID IN (11, 22)");
    }

    @Test
    void selectWithoutWhereStillGetsCondition() throws Exception {
        // COUNT(*) 这类没有 WHERE 的语句曾整条跳过过滤，导致跨院统计
        PlainSelect select = plainSelect("SELECT COUNT(*) FROM DEPT");

        interceptor.setWhere(select, "test");

        assertThat(select.getWhere().toString()).isEqualTo("HOSPITAL_ID IN (11, 22)");
    }

    @Test
    void aliasedTableIsQualifiedWithAlias() throws Exception {
        PlainSelect select = plainSelect(ALIASED_DEPT);

        interceptor.setWhere(select, "test");

        assertThat(select.getWhere().toString()).contains("d.HOSPITAL_ID IN (11, 22)");
    }

    @Test
    void globalTableIsNotFiltered() throws Exception {
        PlainSelect select = plainSelect("SELECT id FROM SYS_USER");

        interceptor.setWhere(select, "test");

        assertThat(select.getWhere()).isNull();
    }

    @Test
    void superAdminIsNotFiltered() throws Exception {
        PlainSelect select = plainSelect(DEPT);

        interceptorFor(null).setWhere(select, "test");

        assertThat(select.getWhere().toString()).isEqualTo("deleted = 0");
    }

    @Test
    void userWithoutHospitalsSeesNothing() throws Exception {
        PlainSelect select = plainSelect(DEPT);

        interceptorFor(List.of()).setWhere(select, "test");

        assertThat(select.getWhere().toString()).contains("1 = 0");
    }

    @Test
    void deptRestrictedScopeNarrowsToDept() throws Exception {
        PlainSelect select = plainSelect("SELECT id FROM PATIENT WHERE deleted = 0");

        interceptorForScope(new HospitalScopeProvider.HospitalScope(List.of(11L, 22L), List.of(31L, 32L), true))
                .setWhere(select, "test");

        assertThat(select.getWhere().toString())
                .contains("HOSPITAL_ID IN (11, 22)")
                .contains("DEPT_ID IN (31, 32)");
    }

    @Test
    void deptConditionIsAliasQualified() throws Exception {
        PlainSelect select = plainSelect("SELECT p.id FROM PATIENT p WHERE p.deleted = 0");

        interceptorForScope(new HospitalScopeProvider.HospitalScope(List.of(11L), List.of(31L), true))
                .setWhere(select, "test");

        assertThat(select.getWhere().toString())
                .contains("p.HOSPITAL_ID IN (11)")
                .contains("p.DEPT_ID IN (31)");
    }

    @Test
    void deptConditionIsSkippedWhenScopeIsCampusLevel() throws Exception {
        PlainSelect select = plainSelect("SELECT id FROM PATIENT");

        interceptorForScope(new HospitalScopeProvider.HospitalScope(List.of(11L, 22L), List.of(31L), false))
                .setWhere(select, "test");

        assertThat(select.getWhere().toString())
                .contains("HOSPITAL_ID IN (11, 22)")
                .doesNotContain("DEPT_ID");
    }

    @Test
    void emptyDeptSetSeesNothing() throws Exception {
        PlainSelect select = plainSelect("SELECT id FROM PATIENT");

        interceptorForScope(new HospitalScopeProvider.HospitalScope(List.of(11L), List.of(), true))
                .setWhere(select, "test");

        assertThat(select.getWhere().toString()).contains("HOSPITAL_ID IN (11)").contains("1 = 0");
    }

    @Test
    void tableWithoutDeptColumnIgnoresDeptRestriction() throws Exception {
        PlainSelect select = plainSelect(DEPT);

        interceptorForScope(new HospitalScopeProvider.HospitalScope(List.of(11L), List.of(31L), true))
                .setWhere(select, "test");

        assertThat(select.getWhere().toString())
                .contains("HOSPITAL_ID IN (11)")
                .doesNotContain("DEPT_ID IN");
    }

    @Test
    void deptRestrictedUpdateIsRewritten() {
        String rewritten = interceptorForScope(
                new HospitalScopeProvider.HospitalScope(List.of(11L), List.of(31L), true))
                .rewriteWriteStatement("UPDATE PATIENT SET name = ? WHERE id = ?");

        assertThat(rewritten).contains("HOSPITAL_ID IN (11)").contains("DEPT_ID IN (31)").contains("id = ?");
    }

    @Test
    void unregisteredTableFailsLoudly() throws Exception {
        PlainSelect select = plainSelect("SELECT id FROM NEW_TABLE");

        assertThatThrownBy(() -> interceptor.setWhere(select, "test"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("数据范围未登记");
    }

    @Test
    void updateStatementIsRewritten() {
        String rewritten = interceptor.rewriteWriteStatement("UPDATE DEPT SET name = ? WHERE id = ? AND deleted = 0");

        assertThat(rewritten).contains("HOSPITAL_ID IN (11, 22)").contains("id = ?");
    }

    @Test
    void deleteStatementIsRewritten() {
        String rewritten = interceptor.rewriteWriteStatement("DELETE FROM DEPT WHERE id = ?");

        assertThat(rewritten).contains("HOSPITAL_ID IN (11, 22)");
    }

    @Test
    void updateOnGlobalTableIsLeftAlone() {
        assertThat(interceptor.rewriteWriteStatement("UPDATE SYS_USER SET status = 0 WHERE id = ?")).isNull();
    }

    @Test
    void updateWithoutScopeIsLeftAlone() {
        assertThat(interceptorFor(null).rewriteWriteStatement("UPDATE DEPT SET name = ? WHERE id = ?")).isNull();
    }

    /** hospitalIds 为 null 表示不限制（超管或无登录态） */
    private HospitalDataPermissionInterceptor interceptorFor(List<Long> hospitalIds) {
        HospitalScopeProvider provider = hospitalIds == null
                ? () -> null
                : () -> new HospitalScopeProvider.HospitalScope(hospitalIds);
        return new HospitalDataPermissionInterceptor(registry, provider);
    }

    private HospitalDataPermissionInterceptor interceptorForScope(HospitalScopeProvider.HospitalScope scope) {
        return new HospitalDataPermissionInterceptor(registry, () -> scope);
    }

    private static PlainSelect plainSelect(String sql) throws Exception {
        return ((Select) CCJSqlParserUtil.parse(sql)).getPlainSelect();
    }
}
