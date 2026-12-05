package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.vo.HospitalBrief;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * 医院数据范围单元测试：超级管理员不限范围、普通用户按授权医院隔离、越权 403，
 * 以及医院存在性（已删除 404）与写入时的启用状态（停用 409）。
 */
@ExtendWith(MockitoExtension.class)
class UserHospitalServiceImplTest {

    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;
    /** 已被逻辑删除的医院 */
    private static final Long HOSPITAL_GONE = 30L;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private ObjectProvider<HospitalInfoProvider> hospitalInfoProvider;

    @Mock
    private HospitalInfoProvider hospitalInfo;

    private UserHospitalServiceImpl userHospitalService;

    @BeforeEach
    void setUp() {
        lenient().when(hospitalInfoProvider.getIfAvailable()).thenReturn(hospitalInfo);
        // 默认：除已删除的医院外都存在且启用
        lenient().when(hospitalInfo.findByIds(any())).thenAnswer(invocation -> {
            Collection<Long> ids = invocation.getArgument(0);
            return ids.stream()
                    .filter(id -> !HOSPITAL_GONE.equals(id))
                    .map(id -> new HospitalBrief(id, "H" + id, "医院" + id, 1))
                    .toList();
        });
        userHospitalService = new UserHospitalServiceImpl(currentUserService, hospitalInfoProvider);
    }

    @Test
    void superAdminIsNotRestrictedByHospitals() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);

        assertThat(userHospitalService.isSuperAdmin()).isTrue();
        assertThatCode(() -> userHospitalService.assertHospitalAccess(HOSPITAL_B)).doesNotThrowAnyException();
    }

    @Test
    void nonSuperAdminSeesOnlyBoundHospitals() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        when(currentUserService.requireCurrentUser()).thenReturn(loginUser(List.of("system:user:list"),
                List.of(HOSPITAL_A)));

        assertThat(userHospitalService.currentAuthorizedHospitalIds()).containsExactly(HOSPITAL_A);
        assertThatCode(() -> userHospitalService.assertHospitalAccess(HOSPITAL_A)).doesNotThrowAnyException();
    }

    @Test
    void foreignHospitalIsRejectedWithForbidden() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        when(currentUserService.requireCurrentUser()).thenReturn(loginUser(List.of("system:user:list"),
                List.of(HOSPITAL_A)));

        assertStatus(() -> userHospitalService.assertHospitalAccess(HOSPITAL_B), ErrorCode.FORBIDDEN);
    }

    @Test
    void nullHospitalIsRejectedForNonSuperAdmin() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);

        assertThatThrownBy(() -> userHospitalService.assertHospitalAccess(null))
                .isInstanceOf(BizException.class);
    }

    @Test
    void nullHospitalIsBadRequestForSuperAdmin() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);

        assertStatus(() -> userHospitalService.requireActiveHospital(null), ErrorCode.BAD_REQUEST);
    }

    @Test
    void anonymousUserIsUnauthorized() {
        when(currentUserService.requireCurrentUser())
                .thenThrow(new BizException(ErrorCode.UNAUTHORIZED));

        assertThatThrownBy(() -> userHospitalService.currentAuthorizedHospitalIds())
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.UNAUTHORIZED.getHttpStatus()));
    }

    @Test
    void superAdminWithoutBindingsReturnsEmptyList() {
        when(currentUserService.requireCurrentUser()).thenReturn(loginUser(List.of("*:*:*"), List.of()));

        assertThat(userHospitalService.currentAuthorizedHospitalIds()).isEmpty();
    }

    @Test
    void deletedHospitalIsRejectedWithNotFoundEvenForBoundUser() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        when(currentUserService.requireCurrentUser()).thenReturn(loginUser(List.of("dept:save"),
                List.of(HOSPITAL_A, HOSPITAL_GONE)));

        assertStatus(() -> userHospitalService.assertHospitalAccess(HOSPITAL_GONE), ErrorCode.NOT_FOUND);
        assertStatus(() -> userHospitalService.requireActiveHospital(HOSPITAL_GONE), ErrorCode.NOT_FOUND);
    }

    @Test
    void deletedHospitalIsRejectedWithNotFoundForSuperAdmin() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);

        assertStatus(() -> userHospitalService.assertHospitalAccess(HOSPITAL_GONE), ErrorCode.NOT_FOUND);
    }

    @Test
    void disabledHospitalIsReadableButNotWritable() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        when(currentUserService.requireCurrentUser()).thenReturn(loginUser(List.of("dept:save"), List.of(HOSPITAL_A)));
        doReturn(List.of(new HospitalBrief(HOSPITAL_A, "H", "医院A", 0))).when(hospitalInfo).findByIds(any());

        assertThatCode(() -> userHospitalService.assertHospitalAccess(HOSPITAL_A)).doesNotThrowAnyException();
        assertStatus(() -> userHospitalService.requireActiveHospital(HOSPITAL_A), ErrorCode.CONFLICT);
    }

    @Test
    void disabledHospitalIsNotWritableEvenForSuperAdmin() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        doReturn(List.of(new HospitalBrief(HOSPITAL_B, "H", "医院B", 0))).when(hospitalInfo).findByIds(any());

        assertStatus(() -> userHospitalService.requireActiveHospital(HOSPITAL_B), ErrorCode.CONFLICT);
    }

    @Test
    void enabledHospitalIsWritable() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        when(currentUserService.requireCurrentUser()).thenReturn(loginUser(List.of("dept:save"), List.of(HOSPITAL_A)));

        assertThatCode(() -> userHospitalService.requireActiveHospital(HOSPITAL_A)).doesNotThrowAnyException();
    }

    @Test
    void missingHospitalModuleSkipsExistenceCheck() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(null);

        assertThatCode(() -> userHospitalService.requireActiveHospital(HOSPITAL_GONE)).doesNotThrowAnyException();
    }

    private static LoginUser loginUser(List<String> permissions, List<Long> hospitalIds) {
        return new LoginUser(1L, "tester", "测试员", List.of("nurse"), permissions, permissions,
                hospitalIds, hospitalIds.isEmpty() ? null : hospitalIds.get(0));
    }

    private static void assertStatus(ThrowingCallable callable, ErrorCode expected) {
        assertThatThrownBy(callable)
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(expected.getHttpStatus()));
    }
}
