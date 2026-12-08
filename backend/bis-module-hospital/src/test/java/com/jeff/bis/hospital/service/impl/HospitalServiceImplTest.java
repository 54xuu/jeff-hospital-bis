package com.jeff.bis.hospital.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.hospital.entity.HospitalDO;
import com.jeff.bis.hospital.mapper.HospitalMapper;
import com.jeff.bis.hospital.storage.HospitalLogoStorage;
import com.jeff.bis.hospital.vo.HospitalPageQuery;
import com.jeff.bis.hospital.vo.HospitalPublicVO;
import com.jeff.bis.hospital.vo.HospitalSaveRequest;
import com.jeff.bis.hospital.vo.HospitalVO;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.spi.HospitalReferenceChecker;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.service.impl.UserHospitalServiceImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 医院管理单元测试：医院数据范围隔离（授权医院过滤、越权 403）与新增权限。
 */
@ExtendWith(MockitoExtension.class)
class HospitalServiceImplTest {

    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;

    @Mock
    private HospitalMapper hospitalMapper;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private ObjectProvider<HospitalInfoProvider> hospitalInfoProvider;

    @Mock
    private ObjectProvider<HospitalReferenceChecker> referenceCheckers;

    @Mock
    private HospitalLogoStorage logoStorage;

    private HospitalServiceImpl hospitalService;

    @BeforeEach
    void setUp() {
        // Lambda 条件需要实体表信息缓存，纯单元测试下手动初始化
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), HospitalDO.class);
        // 默认没有业务模块登记引用检查
        lenient().when(referenceCheckers.orderedStream()).thenReturn(Stream.of());
        hospitalService = new HospitalServiceImpl(hospitalMapper, currentUserService,
                new UserHospitalServiceImpl(currentUserService, hospitalInfoProvider), referenceCheckers,
                logoStorage);
    }

    @Test
    void pageRestrictsQueryToAuthorizedHospitals() {
        loginAs(List.of("hospital:list"), List.of(HOSPITAL_A));
        when(hospitalMapper.selectPage(any(), any())).thenReturn(pageOf(hospital(HOSPITAL_A)));

        PageResult<HospitalVO> result = hospitalService.page(new HospitalPageQuery());

        assertThat(result.getList()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(capturedWrapperParams()).containsValue(HOSPITAL_A);
    }

    @Test
    void pageReturnsNothingWhenUserHasNoAuthorizedHospital() {
        loginAs(List.of("hospital:list"), List.of());

        PageResult<HospitalVO> result = hospitalService.page(new HospitalPageQuery());

        assertThat(result.getList()).isEmpty();
        assertThat(result.getTotal()).isZero();
        verify(hospitalMapper, never()).selectPage(any(), any());
    }

    @Test
    void superAdminPageIsNotRestricted() {
        loginAs(List.of("*:*:*"), List.of());
        when(hospitalMapper.selectPage(any(), any())).thenReturn(pageOf(hospital(HOSPITAL_A), hospital(HOSPITAL_B)));

        PageResult<HospitalVO> result = hospitalService.page(new HospitalPageQuery());

        assertThat(result.getList()).hasSize(2);
        assertThat(capturedWrapperParams()).doesNotContainValue(HOSPITAL_A);
    }

    @Test
    void enabledListIsRestrictedToAuthorizedHospitals() {
        loginAs(List.of("hospital:list"), List.of(HOSPITAL_A));
        when(hospitalMapper.selectList(any())).thenReturn(List.of(hospital(HOSPITAL_A)));

        List<HospitalVO> list = hospitalService.listEnabled();

        assertThat(list).hasSize(1);
        assertThat(capturedListWrapperParams()).containsValue(HOSPITAL_A);
    }

    @Test
    void nonSuperAdminCannotCreateHospital() {
        loginAs(List.of("hospital:save"), List.of(HOSPITAL_A));

        assertThatThrownBy(() -> hospitalService.create(saveRequest()))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(hospitalMapper, never()).insert(any(HospitalDO.class));
    }

    @Test
    void superAdminCanCreateHospital() {
        loginAs(List.of("*:*:*"), List.of());
        when(hospitalMapper.selectCount(any())).thenReturn(0L);

        HospitalVO created = hospitalService.create(saveRequest());

        assertThat(created.code()).isEqualTo("H001");
        assertThat(created.status()).isEqualTo(1);
        verify(hospitalMapper).insert(any(HospitalDO.class));
    }

    @Test
    void updatingForeignHospitalIsForbidden() {
        loginAs(List.of("hospital:save"), List.of(HOSPITAL_A));
        when(hospitalMapper.selectById(HOSPITAL_B)).thenReturn(hospital(HOSPITAL_B));

        assertThatThrownBy(() -> hospitalService.update(HOSPITAL_B, saveRequest()))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(hospitalMapper, never()).update(any(), any());
    }

    @Test
    void deletingForeignHospitalIsForbidden() {
        loginAs(List.of("hospital:delete"), List.of(HOSPITAL_A));
        when(hospitalMapper.selectById(HOSPITAL_B)).thenReturn(hospital(HOSPITAL_B));

        assertThatThrownBy(() -> hospitalService.delete(HOSPITAL_B))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(hospitalMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void duplicateCodeIsRejectedWithConflict() {
        loginAs(List.of("*:*:*"), List.of());
        when(hospitalMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> hospitalService.create(saveRequest()))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    assertThat(((BizException) ex).getHttpStatus()).isEqualTo(ErrorCode.CONFLICT.getHttpStatus());
                    assertThat(ex.getMessage()).contains("医院编码已存在");
                });
    }

    @Test
    void boundUserCannotUpdateOrDisableHospital() {
        loginAs(List.of("hospital:save"), List.of(HOSPITAL_A));
        when(hospitalMapper.selectById(HOSPITAL_A)).thenReturn(hospital(HOSPITAL_A));

        assertForbidden(() -> hospitalService.update(HOSPITAL_A, saveRequest()));
        assertForbidden(() -> hospitalService.updateStatus(HOSPITAL_A, 0));
        verify(hospitalMapper, never()).update(any(), any());
    }

    @Test
    void superAdminCanUpdateHospital() {
        loginAs(List.of("*:*:*"), List.of());
        when(hospitalMapper.selectById(HOSPITAL_A)).thenReturn(hospital(HOSPITAL_A));
        when(hospitalMapper.selectCount(any())).thenReturn(0L);

        HospitalVO updated = hospitalService.update(HOSPITAL_A, saveRequest());

        assertThat(updated.id()).isEqualTo(HOSPITAL_A);
        verify(hospitalMapper).update(any(), any());
    }

    @Test
    void deletingHospitalWithBusinessDataIsRejected() {
        loginAs(List.of("*:*:*"), List.of());
        when(hospitalMapper.selectById(HOSPITAL_A)).thenReturn(hospital(HOSPITAL_A));
        HospitalReferenceChecker deptChecker = checker("科室", 3);
        HospitalReferenceChecker patientChecker = checker("患者", 0);
        HospitalReferenceChecker userChecker = checker("授权用户", 2);
        when(referenceCheckers.orderedStream()).thenReturn(Stream.of(deptChecker, patientChecker, userChecker));

        assertThatThrownBy(() -> hospitalService.delete(HOSPITAL_A))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    assertThat(((BizException) ex).getHttpStatus()).isEqualTo(ErrorCode.CONFLICT.getHttpStatus());
                    assertThat(ex.getMessage()).contains("科室 3 条").contains("授权用户 2 条").doesNotContain("患者");
                });
        verify(hospitalMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void superAdminCanDeleteHospitalWithoutBusinessData() {
        loginAs(List.of("*:*:*"), List.of());
        when(hospitalMapper.selectById(HOSPITAL_B)).thenReturn(hospital(HOSPITAL_B));

        hospitalService.delete(HOSPITAL_B);

        verify(hospitalMapper).deleteById(HOSPITAL_B);
        verify(logoStorage).delete(HOSPITAL_B);
    }

    @Test
    void listEnabledForLoginReturnsAllEnabledHospitalsInOrder() {
        HospitalDO first = hospital(HOSPITAL_A);
        first.setLogoUrl("/api/public/hospital-logo/10?v=1");
        HospitalDO second = hospital(HOSPITAL_B);
        second.setLogoUrl("https://example.com/logo.png");
        when(hospitalMapper.selectEnabledForPublic()).thenReturn(List.of(first, second));

        List<HospitalPublicVO> hospitals = hospitalService.listEnabledForLogin();

        assertThat(hospitals).hasSize(2);
        assertThat(hospitals.get(0).id()).isEqualTo(HOSPITAL_A);
        assertThat(hospitals.get(0).name()).isEqualTo("医院10");
        assertThat(hospitals.get(0).logoUrl()).isEqualTo("/api/public/hospital-logo/10?v=1");
        assertThat(hospitals.get(1).logoUrl()).isEqualTo("https://example.com/logo.png");
    }

    @Test
    void listEnabledForLoginReturnsEmptyWhenNoEnabledHospital() {
        when(hospitalMapper.selectEnabledForPublic()).thenReturn(List.of());

        assertThat(hospitalService.listEnabledForLogin()).isEmpty();
    }

    @Test
    void superAdminCanUploadLogo() {
        loginAs(List.of("*:*:*"), List.of());
        HospitalDO existing = hospital(HOSPITAL_A);
        when(hospitalMapper.selectById(HOSPITAL_A)).thenReturn(existing);
        when(logoStorage.save(eq(HOSPITAL_A), any(MultipartFile.class)))
                .thenReturn(new HospitalLogoStorage.StoredLogo("/api/public/hospital-logo/10"));

        HospitalVO updated = hospitalService.updateLogo(HOSPITAL_A, mock(MultipartFile.class));

        assertThat(updated.id()).isEqualTo(HOSPITAL_A);
        verify(logoStorage).save(eq(HOSPITAL_A), any(MultipartFile.class));
        verify(hospitalMapper).update(any(), any());
    }

    @Test
    void boundUserCannotUploadLogo() {
        loginAs(List.of("hospital:save"), List.of(HOSPITAL_A));
        when(hospitalMapper.selectById(HOSPITAL_A)).thenReturn(hospital(HOSPITAL_A));

        assertForbidden(() -> hospitalService.updateLogo(HOSPITAL_A, mock(MultipartFile.class)));
        verify(logoStorage, never()).save(any(), any());
    }

    private HospitalReferenceChecker checker(String name, long count) {
        HospitalReferenceChecker checker = mock(HospitalReferenceChecker.class);
        lenient().when(checker.referenceName()).thenReturn(name);
        lenient().when(checker.countReferences(any())).thenReturn(count);
        return checker;
    }

    private static void assertForbidden(ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
    }

    private void loginAs(List<String> permissions, List<Long> hospitalIds) {
        // 各用例触发的校验路径不同（超管短路时不读取登录用户），用 lenient 避免多余桩报错
        lenient().when(currentUserService.isSuperAdmin()).thenReturn(permissions.contains("*:*:*"));
        lenient().when(currentUserService.requireCurrentUser()).thenReturn(new LoginUser(1L, "tester", "测试员",
                List.of("nurse"), permissions, permissions, hospitalIds,
                hospitalIds.isEmpty() ? null : hospitalIds.get(0)));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> capturedWrapperParams() {
        ArgumentCaptor<Wrapper<HospitalDO>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(hospitalMapper).selectPage(any(), captor.capture());
        return wrapperParams(captor.getValue());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> capturedListWrapperParams() {
        ArgumentCaptor<Wrapper<HospitalDO>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(hospitalMapper).selectList(captor.capture());
        return wrapperParams(captor.getValue());
    }

    /**
     * 条件参数在生成 SQL 片段时才写入参数表，因此先取片段再断言参数。
     */
    private static Map<String, Object> wrapperParams(Wrapper<HospitalDO> wrapper) {
        AbstractWrapper<HospitalDO, ?, ?> abstractWrapper = (AbstractWrapper<HospitalDO, ?, ?>) wrapper;
        abstractWrapper.getSqlSegment();
        return abstractWrapper.getParamNameValuePairs();
    }

    private static Page<HospitalDO> pageOf(HospitalDO... hospitals) {
        Page<HospitalDO> page = new Page<>(1, 10);
        page.setRecords(List.of(hospitals));
        page.setTotal(hospitals.length);
        return page;
    }

    private static HospitalDO hospital(Long id) {
        HospitalDO hospital = new HospitalDO();
        hospital.setId(id);
        hospital.setCode("H" + id);
        hospital.setName("医院" + id);
        hospital.setStatus(1);
        hospital.setSortOrder(0);
        hospital.setDeleted(0);
        return hospital;
    }

    private static HospitalSaveRequest saveRequest() {
        return new HospitalSaveRequest("H001", 900000000000001001L, "测试医院", "三级甲等", "公立", "北京市",
                "010-88888888", 500, 1, 1, null, null);
    }
}
