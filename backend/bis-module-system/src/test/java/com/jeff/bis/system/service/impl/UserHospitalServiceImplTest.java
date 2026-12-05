package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.LoginUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * 医院数据范围单元测试：超级管理员不限范围、普通用户按授权医院隔离、越权抛 403。
 */
@ExtendWith(MockitoExtension.class)
class UserHospitalServiceImplTest {

    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;

    @Mock
    private CurrentUserService currentUserService;

    private UserHospitalServiceImpl userHospitalService;

    @BeforeEach
    void setUp() {
        userHospitalService = new UserHospitalServiceImpl(currentUserService);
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

        assertThatThrownBy(() -> userHospitalService.assertHospitalAccess(HOSPITAL_B))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
    }

    @Test
    void nullHospitalIsRejectedForNonSuperAdmin() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);

        assertThatThrownBy(() -> userHospitalService.assertHospitalAccess(null))
                .isInstanceOf(BizException.class);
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

    private static LoginUser loginUser(List<String> permissions, List<Long> hospitalIds) {
        return new LoginUser(1L, "tester", "测试员", List.of("nurse"), permissions, permissions,
                hospitalIds, hospitalIds.isEmpty() ? null : hospitalIds.get(0));
    }
}
