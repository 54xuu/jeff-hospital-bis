package com.jeff.bis.it;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jeff.bis.dept.entity.DeptDO;
import com.jeff.bis.dept.mapper.DeptMapper;
import com.jeff.bis.hospital.entity.HospitalDO;
import com.jeff.bis.hospital.mapper.HospitalMapper;
import com.jeff.bis.patient.entity.PatientDO;
import com.jeff.bis.patient.mapper.PatientMapper;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 医院数据自动隔离的达梦集成测试：在独立的测试模式 {@link DmTestSchema#SCHEMA} 上跑真实 SQL。
 *
 * <p>覆盖：非超管只见授权医院、按 ID 读外院为空、改删外院不生效、分页与隔离同时生效、
 * 超管不受限、无登录态不受限、未登记的表直接报错。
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
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HospitalDataScopeIT {

    private static final long HOSPITAL_A = 9001L;
    private static final long HOSPITAL_B = 9002L;
    private static final long DEPT_A = 9101L;
    private static final long DEPT_B = 9102L;
    private static final long PATIENT_A = 9201L;
    private static final long PATIENT_B = 9202L;
    private static final long USER_ID = 9301L;

    @Autowired
    private HospitalMapper hospitalMapper;
    @Autowired
    private DeptMapper deptMapper;
    @Autowired
    private PatientMapper patientMapper;
    @Autowired
    private SysUserMapper userMapper;
    @Autowired
    private UnregisteredTableMapper unregisteredTableMapper;

    static {
        // 只拼接连接串（不连库）：上下文的 datasource.url 引用该属性，必须早于上下文创建
        System.setProperty("BIS_IT_JDBC_URL", DmTestSchema.jdbcUrl());
    }

    @BeforeAll
    static void prepareUnregisteredTable() {
        // 迁移完成后建一张未登记的表，验证拦截器「未登记即报错」
        DmTestSchema.createUnregisteredTable();
    }

    /**
     * 测试数据只插一次：同一个固定 ID 重复插入会撞主键；各用例只读，唯一的写操作是「改删外院」
     * （被隔离拦住，不会真的改到数据）。
     */
    @BeforeAll
    void insertFixtures() {
        insertHospital(HOSPITAL_A, "IT_HA", "集成测试医院A");
        insertHospital(HOSPITAL_B, "IT_HB", "集成测试医院B");
        insertDept(DEPT_A, HOSPITAL_A, "IT_DA");
        insertDept(DEPT_B, HOSPITAL_B, "IT_DB");
        insertPatient(PATIENT_A, HOSPITAL_A, "IT_PA");
        insertPatient(PATIENT_B, HOSPITAL_B, "IT_PB");
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("非超管只见授权医院：医院、科室、患者三类查询都被追加医院条件")
    void nonSuperAdminOnlySeesAuthorizedHospital() {
        loginAs(false, HOSPITAL_A);

        List<HospitalDO> hospitals = hospitalMapper.selectList(new LambdaQueryWrapper<>());
        List<DeptDO> depts = deptMapper.selectList(new LambdaQueryWrapper<>());
        List<PatientDO> patients = patientMapper.selectList(new LambdaQueryWrapper<>());

        assertThat(hospitals).extracting(HospitalDO::getId).containsExactly(HOSPITAL_A);
        assertThat(depts).extracting(DeptDO::getId).containsExactly(DEPT_A);
        assertThat(patients).extracting(PatientDO::getId).containsExactly(PATIENT_A);
    }

    @Test
    @DisplayName("按 ID 读外院数据为空")
    void readingAnotherHospitalByIdReturnsNull() {
        loginAs(false, HOSPITAL_A);

        assertThat(deptMapper.selectById(DEPT_A)).isNotNull();
        assertThat(deptMapper.selectById(DEPT_B)).isNull();
        assertThat(patientMapper.selectById(PATIENT_B)).isNull();
        assertThat(hospitalMapper.selectById(HOSPITAL_B)).isNull();
    }

    @Test
    @DisplayName("改、删外院数据不生效，本院数据不受影响")
    void updateAndDeleteOnAnotherHospitalDoesNotTakeEffect() {
        loginAs(false, HOSPITAL_A);

        DeptDO foreign = deptMapper.selectById(DEPT_B);
        assertThat(foreign).as("按 ID 读不到外院科室").isNull();
        // 直接构造带外院 ID 的更新与删除：条件里带医院范围，影响行数必须是 0
        DeptDO patch = new DeptDO();
        patch.setId(DEPT_B);
        patch.setName("被篡改");
        assertThat(deptMapper.updateById(patch)).isZero();
        assertThat(deptMapper.deleteById(DEPT_B)).isZero();

        SecurityContextHolder.clearContext();
        assertThat(deptMapper.selectById(DEPT_B).getName()).isEqualTo("集成测试科室B");
    }

    @Test
    @DisplayName("分页查询同样只统计授权医院的数据")
    void paginationCountsOnlyAuthorizedHospital() {
        loginAs(false, HOSPITAL_A);

        Page<DeptDO> page = deptMapper.selectPage(new Page<>(1, 10), new LambdaQueryWrapper<>());

        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords()).extracting(DeptDO::getId).containsExactly(DEPT_A);
    }

    @Test
    @DisplayName("一个医院都没授权的用户查不到任何数据")
    void userWithoutAnyHospitalSeesNothing() {
        loginAs(false);

        assertThat(deptMapper.selectList(new LambdaQueryWrapper<>())).isEmpty();
        assertThat(patientMapper.selectList(new LambdaQueryWrapper<>())).isEmpty();
        assertThat(hospitalMapper.selectList(new LambdaQueryWrapper<>())).isEmpty();
    }

    @Test
    @DisplayName("超级管理员不受医院限制")
    void superAdminIsNotFiltered() {
        loginAs(true, HOSPITAL_A);

        assertThat(hospitalMapper.selectList(new LambdaQueryWrapper<>()))
                .extracting(HospitalDO::getId).contains(HOSPITAL_A, HOSPITAL_B);
        assertThat(deptMapper.selectById(DEPT_B)).isNotNull();
    }

    @Test
    @DisplayName("没有登录态（启动初始化、定时任务）不受限制")
    void noLoginMeansNoFilter() {
        assertThat(deptMapper.selectList(new LambdaQueryWrapper<>()))
                .extracting(DeptDO::getId).contains(DEPT_A, DEPT_B);
        assertThat(userMapper.selectCount(new LambdaQueryWrapper<SysUserDO>())).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("未登记的表直接报错，而不是悄悄不加条件")
    void unregisteredTableFailsLoudly() {
        loginAs(false, HOSPITAL_A);

        assertThatThrownBy(() -> unregisteredTableMapper.count())
                .hasMessageContaining("数据范围未登记")
                .hasMessageContaining(DmTestSchema.UNREGISTERED_TABLE);
    }

    // ---------- 辅助方法 ----------

    private void insertHospital(long id, String code, String name) {
        HospitalDO hospital = new HospitalDO();
        hospital.setId(id);
        hospital.setCode(code);
        hospital.setName(name);
        hospital.setSortOrder(0);
        hospital.setStatus(1);
        hospital.setDeleted(0);
        hospital.setCreateTime(LocalDateTime.now());
        hospitalMapper.insert(hospital);
    }

    private void insertDept(long id, long hospitalId, String code) {
        DeptDO dept = new DeptDO();
        dept.setId(id);
        dept.setHospitalId(hospitalId);
        dept.setCode(code);
        dept.setName("集成测试科室" + code.substring(code.length() - 1));
        dept.setSortOrder(0);
        dept.setStatus(1);
        dept.setDeleted(0);
        dept.setCreateTime(LocalDateTime.now());
        deptMapper.insert(dept);
    }

    private void insertPatient(long id, long hospitalId, String patientNo) {
        PatientDO patient = new PatientDO();
        patient.setId(id);
        patient.setHospitalId(hospitalId);
        patient.setPatientNo(patientNo);
        patient.setName("集成测试患者" + patientNo.substring(patientNo.length() - 1));
        patient.setGender("unknown");
        patient.setStatus(1);
        patient.setDeleted(0);
        patient.setCreateTime(LocalDateTime.now());
        patientMapper.insert(patient);
    }

    /**
     * 写入登录态；数据隔离从安全上下文取当前用户，与真实请求一致。
     */
    private void loginAs(boolean superAdmin, Long... hospitalIds) {
        List<String> permissions = superAdmin ? List.of("*:*:*") : List.of();
        LoginUser user = new LoginUser(USER_ID, superAdmin ? "it_admin" : "it_user", "集成测试用户",
                List.of("it_role"), permissions, permissions, List.of(hospitalIds),
                hospitalIds.length == 0 ? null : hospitalIds[0]);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}
