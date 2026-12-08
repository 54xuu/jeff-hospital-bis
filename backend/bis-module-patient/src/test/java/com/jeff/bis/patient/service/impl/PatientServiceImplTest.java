package com.jeff.bis.patient.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.patient.entity.PatientDO;
import com.jeff.bis.patient.mapper.PatientMapper;
import com.jeff.bis.patient.vo.PatientPageQuery;
import com.jeff.bis.patient.vo.PatientSaveRequest;
import com.jeff.bis.patient.vo.PatientVO;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.vo.HospitalBrief;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.service.impl.UserHospitalServiceImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 患者管理单元测试：列表脱敏、详情完整值、医院数据范围隔离与唯一性冲突。
 */
@ExtendWith(MockitoExtension.class)
class PatientServiceImplTest {

    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;
    private static final Long PATIENT_ID = 100L;
    private static final Long DEPT_ER = 30L;

    private static final String ID_NO = "110101199001011237";
    private static final String PHONE = "13812345678";
    private static final String ADDRESS = "北京市海淀区中关村大街1号院3号楼502室";

    @Mock
    private PatientMapper patientMapper;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private ObjectProvider<HospitalInfoProvider> hospitalInfoProvider;

    @Mock
    private HospitalInfoProvider hospitalInfo;

    private PatientServiceImpl patientService;

    @BeforeEach
    void setUp() {
        lenient().when(hospitalInfoProvider.getIfAvailable()).thenReturn(hospitalInfo);
        // 默认所有医院都存在且启用
        lenient().when(hospitalInfo.findByIds(any())).thenAnswer(invocation -> {
            java.util.Collection<Long> ids = invocation.getArgument(0);
            return ids.stream().map(id -> new HospitalBrief(id, "H" + id, "医院" + id, 1)).toList();
        });
        patientService = new PatientServiceImpl(patientMapper, currentUserService,
                new UserHospitalServiceImpl(currentUserService, hospitalInfoProvider));
    }

    @Test
    void pageMasksSensitiveFields() {
        loginAs(List.of("patient:list"), List.of(HOSPITAL_A));
        when(patientMapper.selectPage(any(), any())).thenReturn(pageOf(patient(HOSPITAL_A)));

        PageResult<PatientVO> result = patientService.page(new PatientPageQuery());

        PatientVO vo = result.getList().get(0);
        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(vo.idNo()).isEqualTo("1101**********1237").isNotEqualTo(ID_NO);
        assertThat(vo.phone()).isEqualTo("138****5678").isNotEqualTo(PHONE);
        assertThat(vo.address()).isEqualTo("北京市海淀区******").isNotEqualTo(ADDRESS);
        assertThat(vo.name()).isEqualTo("张三");
    }

    @Test
    void detailReturnsFullSensitiveFields() {
        loginAs(List.of("patient:detail"), List.of(HOSPITAL_A));
        when(patientMapper.selectById(PATIENT_ID)).thenReturn(patient(HOSPITAL_A));

        PatientVO vo = patientService.detail(PATIENT_ID);

        assertThat(vo.idNo()).isEqualTo(ID_NO);
        assertThat(vo.phone()).isEqualTo(PHONE);
        assertThat(vo.address()).isEqualTo(ADDRESS);
    }

    @Test
    void pageReturnsNothingWhenUserHasNoAuthorizedHospital() {
        loginAs(List.of("patient:list"), List.of());

        PageResult<PatientVO> result = patientService.page(new PatientPageQuery());

        assertThat(result.getList()).isEmpty();
        verify(patientMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageOfForeignHospitalIsForbidden() {
        loginAs(List.of("patient:list"), List.of(HOSPITAL_A));
        PatientPageQuery query = new PatientPageQuery();
        query.setHospitalId(HOSPITAL_B);

        assertThatThrownBy(() -> patientService.page(query))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(patientMapper, never()).selectPage(any(), any());
    }

    @Test
    void detailOfForeignHospitalIsForbidden() {
        loginAs(List.of("patient:detail"), List.of(HOSPITAL_A));
        when(patientMapper.selectById(PATIENT_ID)).thenReturn(patient(HOSPITAL_B));

        assertThatThrownBy(() -> patientService.detail(PATIENT_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
    }

    @Test
    void duplicatePatientNoIsRejected() {
        loginAs(List.of("patient:save"), List.of(HOSPITAL_A));
        when(patientMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> patientService.create(saveRequest(HOSPITAL_A)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    assertThat(((BizException) ex).getHttpStatus()).isEqualTo(ErrorCode.CONFLICT.getHttpStatus());
                    assertThat(ex.getMessage()).contains("患者编号已存在");
                });
        verify(patientMapper, never()).insert(any(PatientDO.class));
    }

    @Test
    void creatingInForeignHospitalIsForbidden() {
        loginAs(List.of("patient:save"), List.of(HOSPITAL_A));

        assertThatThrownBy(() -> patientService.create(saveRequest(HOSPITAL_B)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(patientMapper, never()).insert(any(PatientDO.class));
    }

    @Test
    void deletingForeignPatientIsForbidden() {
        loginAs(List.of("patient:delete"), List.of(HOSPITAL_A));
        when(patientMapper.selectById(PATIENT_ID)).thenReturn(patient(HOSPITAL_B));

        assertThatThrownBy(() -> patientService.delete(PATIENT_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(patientMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void saveResponseIsMaskedWithoutDetailPermission() {
        loginAs(List.of("patient:save"), List.of(HOSPITAL_A));

        PatientVO created = patientService.create(saveRequest(HOSPITAL_A));

        assertThat(created.idNo()).isEqualTo("1101**********1237");
        assertThat(created.phone()).isEqualTo("138****5678");
        assertThat(created.address()).isEqualTo("北京市海淀区******");
    }

    @Test
    void saveResponseIsFullWithDetailPermission() {
        loginAs(List.of("patient:save", "patient:detail"), List.of(HOSPITAL_A));

        PatientVO created = patientService.create(saveRequest(HOSPITAL_A));

        assertThat(created.idNo()).isEqualTo(ID_NO);
        assertThat(created.phone()).isEqualTo(PHONE);
        assertThat(created.address()).isEqualTo(ADDRESS);
    }

    @Test
    void creatingInDisabledHospitalIsRejected() {
        loginAs(List.of("patient:save"), List.of(HOSPITAL_A));
        doReturn(List.of(new HospitalBrief(HOSPITAL_A, "H", "医院A", 0))).when(hospitalInfo).findByIds(any());

        assertThatThrownBy(() -> patientService.create(saveRequest(HOSPITAL_A)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    assertThat(((BizException) ex).getHttpStatus()).isEqualTo(ErrorCode.CONFLICT.getHttpStatus());
                    assertThat(ex.getMessage()).contains("医院已停用");
                });
        verify(patientMapper, never()).insert(any(PatientDO.class));
    }

    @Test
    void creatingInDeletedHospitalIsRejected() {
        loginAs(List.of("*:*:*"), List.of());
        doReturn(List.of()).when(hospitalInfo).findByIds(any());

        assertThatThrownBy(() -> patientService.create(saveRequest(HOSPITAL_B)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.NOT_FOUND.getHttpStatus()));
        verify(patientMapper, never()).insert(any(PatientDO.class));
    }

    @Test
    void creatingPatientRecordsOperatorDept() {
        loginAs(List.of("patient:save"), List.of(HOSPITAL_A));
        lenient().when(currentUserService.currentDeptId()).thenReturn(DEPT_ER);

        PatientVO created = patientService.create(saveRequest(HOSPITAL_A));

        ArgumentCaptor<PatientDO> inserted = ArgumentCaptor.forClass(PatientDO.class);
        verify(patientMapper).insert(inserted.capture());
        assertThat(inserted.getValue().getDeptId()).isEqualTo(DEPT_ER);
        assertThat(created.deptId()).isEqualTo(DEPT_ER);
    }

    @Test
    void creatingPatientWithoutStaffProfileLeavesDeptEmpty() {
        loginAs(List.of("patient:save"), List.of(HOSPITAL_A));
        lenient().when(currentUserService.currentDeptId()).thenReturn(null);

        PatientVO created = patientService.create(saveRequest(HOSPITAL_A));

        assertThat(created.deptId()).isNull();
    }

    private void loginAs(List<String> permissions, List<Long> hospitalIds) {
        lenient().when(currentUserService.isSuperAdmin()).thenReturn(permissions.contains("*:*:*"));
        lenient().when(currentUserService.requireCurrentUser()).thenReturn(new LoginUser(1L, "tester", "测试员",
                List.of("nurse"), permissions, permissions, hospitalIds,
                hospitalIds.isEmpty() ? null : hospitalIds.get(0)));
    }

    private static Page<PatientDO> pageOf(PatientDO... patients) {
        Page<PatientDO> page = new Page<>(1, 10);
        page.setRecords(List.of(patients));
        page.setTotal(patients.length);
        return page;
    }

    private static PatientDO patient(Long hospitalId) {
        PatientDO patient = new PatientDO();
        patient.setId(PATIENT_ID);
        patient.setHospitalId(hospitalId);
        patient.setPatientNo("P001");
        patient.setName("张三");
        patient.setGender("male");
        patient.setBirthday(LocalDate.of(1990, 1, 1));
        patient.setIdType("id_card");
        patient.setIdNo(ID_NO);
        patient.setPhone(PHONE);
        patient.setAddress(ADDRESS);
        patient.setInsuranceNo("Y001");
        patient.setStatus(1);
        patient.setDeleted(0);
        return patient;
    }

    private static PatientSaveRequest saveRequest(Long hospitalId) {
        return new PatientSaveRequest(hospitalId, "P001", "张三", "male", LocalDate.of(1990, 1, 1),
                "id_card", ID_NO, PHONE, ADDRESS, "Y001", 1, null,
                "han", "married", "staff", "测试单位", "A", "张三家属", PHONE, "配偶");
    }
}
