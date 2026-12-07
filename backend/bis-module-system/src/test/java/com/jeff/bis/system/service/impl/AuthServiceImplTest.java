package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.security.PasswordPolicy;
import com.jeff.bis.framework.security.PasswordPolicyProperties;
import com.jeff.bis.framework.store.OnlineSessionRegistry;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.security.ActiveHospitalSession;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.security.SecuritySnapshotService;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.service.LoginLockService;
import com.jeff.bis.system.spi.DeptInfoProvider;
import com.jeff.bis.system.spi.StaffDeptProvider;
import com.jeff.bis.system.vo.HospitalBrief;
import com.jeff.bis.system.vo.LoginRequest;
import com.jeff.bis.system.vo.UserSnapshotVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 认证服务单元测试：成功登录、口令错误、账号停用、锁定与登出。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String USERNAME = "tester";
    private static final String RAW_PASSWORD = "Passw0rd!123";
    private static final String WRONG_PASSWORD = "WrongPassw0rd!";
    private static final Long USER_ID = 1001L;
    private static final int STATUS_ENABLED = 1;
    private static final int STATUS_DISABLED = 0;

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();
    private static final String PASSWORD_HASH = PASSWORD_ENCODER.encode(RAW_PASSWORD);

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private LoginLockService loginLockService;
    @Mock
    private SecuritySnapshotService securitySnapshotService;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private SecurityContextRepository securityContextRepository;
    @Mock
    private ObjectProvider<HospitalInfoProvider> hospitalInfoProvider;
    @Mock
    private ObjectProvider<StaffDeptProvider> staffDeptProvider;
    @Mock
    private ObjectProvider<DeptInfoProvider> deptInfoProvider;
    @Mock
    private OnlineSessionRegistry onlineSessionRegistry;
    @Mock
    private PasswordManager passwordManager;

    private AuthServiceImpl authService;
    private SysUserDO user;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(userMapper, PASSWORD_ENCODER, loginLockService, securitySnapshotService,
                currentUserService, auditLogService, securityContextRepository, hospitalInfoProvider,
                staffDeptProvider, deptInfoProvider, onlineSessionRegistry, passwordManager,
                new PasswordPolicy(new PasswordPolicyProperties()));
        user = new SysUserDO();
        user.setId(USER_ID);
        user.setUsername(USERNAME);
        user.setPasswordHash(PASSWORD_HASH);
        user.setDisplayName("测试员");
        user.setStatus(STATUS_ENABLED);
    }

    @Test
    void loginSuccessEstablishesSessionAndReturnsSnapshot() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD), request, response);

        assertThat(snapshot.userId()).isEqualTo(USER_ID);
        assertThat(snapshot.username()).isEqualTo(USERNAME);
        assertThat(snapshot.roleCodes()).containsExactly("nurse");
        assertThat(snapshot.permissions()).containsExactly("system:user:list");
        assertThat(snapshot.hospitals()).extracting("id").containsExactly(10L, 20L);
        assertThat(snapshot.defaultHospitalId()).isEqualTo(10L);
        assertThat(request.getSession(false)).isNotNull();
        verify(securityContextRepository).saveContext(any(), eq(request), eq(response));
        verify(loginLockService).clear(USERNAME);
        verify(auditLogService).record(USERNAME, "auth:login", "user", String.valueOf(USER_ID),
                AuditRecord.AuditResult.SUCCESS, null);
        // 登录成功后在在线会话登记中写入会话 ID 与用户信息
        verify(onlineSessionRegistry).register(anyString(), eq(USER_ID), eq(USERNAME), eq("测试员"));
    }

    @Test
    void superAdminSnapshotOnlyReturnsAllPermissionCode() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(new LoginUser(USER_ID, USERNAME, "测试员",
                List.of("super_admin"), List.of("*:*:*", "system:user:list"),
                List.of("*:*:*", "system:user:list"), List.of(), null));

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse());

        assertThat(snapshot.permissions()).containsExactly("*:*:*");
        assertThat(snapshot.hospitals()).isEmpty();
        assertThat(snapshot.defaultHospitalId()).isNull();
    }

    @Test
    void wrongPasswordReturnsSpecificReasonWithoutHttp401() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login(new LoginRequest(USERNAME, WRONG_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    BizException bizException = (BizException) ex;
                    assertThat(bizException.getMessage()).isEqualTo("用户名或密码错误");
                    assertThat(bizException.getCode()).isEqualTo(ErrorCode.BIZ_ERROR.getCode());
                    assertThat(bizException.getHttpStatus()).isEqualTo(200);
                });
        verify(loginLockService).recordFailure(USERNAME);
        verify(auditLogService).record(USERNAME, "auth:login", "user", String.valueOf(USER_ID),
                AuditRecord.AuditResult.FAILURE, "用户名或密码错误");
        verify(securityContextRepository, never()).saveContext(any(), any(), any());
        verify(onlineSessionRegistry, never()).register(anyString(), any(), anyString(), anyString());
    }

    @Test
    void disabledAccountReturnsSpecificReason() {
        user.setStatus(STATUS_DISABLED);
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOf(BizException.class)
                .hasMessage("账号已停用");
        verify(loginLockService, never()).recordFailure(anyString());
        verify(auditLogService).record(USERNAME, "auth:login", "user", String.valueOf(USER_ID),
                AuditRecord.AuditResult.FAILURE, "账号已停用");
    }

    @Test
    void disabledAccountWithWrongPasswordReportsBadCredentials() {
        // 先验密码再报停用：避免通过「账号已停用」的提示枚举出哪些用户名存在
        user.setStatus(STATUS_DISABLED);
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login(new LoginRequest(USERNAME, WRONG_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOf(BizException.class)
                .hasMessage("用户名或密码错误");
        verify(loginLockService).recordFailure(USERNAME);
        verify(loginLockService).recordFailureByIp(anyString());
    }

    @Test
    void lockedIpRejectsBeforePasswordCheck() {
        when(loginLockService.remainingLockSecondsByIp(anyString())).thenReturn(600L);

        assertThatThrownBy(() -> authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("当前网络登录失败次数过多")
                .hasMessageContaining("10 分钟");
        verify(userMapper, never()).selectOne(any());
    }

    @Test
    void loginReportsMustChangePasswordWhenFlagSet() {
        user.setMustChangePassword(1);
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(null);

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse());

        assertThat(snapshot.mustChangePassword()).isTrue();
    }

    @Test
    void loginReportsMustChangePasswordWhenPasswordExpired() {
        // 从未记录密码修改时间：按策略视为已过期，强制用户改密
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(null);

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse());

        assertThat(snapshot.mustChangePassword()).isTrue();
    }

    @Test
    void loginWithAuthorizedHospitalUsesItAsDefaultHospital() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        HospitalInfoProvider provider = mock(HospitalInfoProvider.class);
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(provider);
        when(provider.findByIds(List.of(10L, 20L))).thenReturn(List.of(
                new HospitalBrief(10L, "H001", "主院区", 1),
                new HospitalBrief(20L, "H002", "西院区", 1)));
        when(provider.findByIds(List.of(20L)))
                .thenReturn(List.of(new HospitalBrief(20L, "H002", "西院区", 1)));
        MockHttpServletRequest request = new MockHttpServletRequest();

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD, 20L), request,
                new MockHttpServletResponse());

        assertThat(snapshot.defaultHospitalId()).isEqualTo(20L);
        assertThat(snapshot.defaultHospitalName()).isEqualTo("西院区");
        assertThat(ActiveHospitalSession.get(request)).isEqualTo(20L);
    }

    @Test
    void loginWithUnauthorizedHospitalIsRejected() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThatThrownBy(() -> authService.login(new LoginRequest(USERNAME, RAW_PASSWORD, 99L), request,
                new MockHttpServletResponse()))
                .isInstanceOf(BizException.class)
                .hasMessage("未授权该院区");
        verify(auditLogService).record(USERNAME, "auth:login", "user", String.valueOf(USER_ID),
                AuditRecord.AuditResult.FAILURE, "未授权该院区");
        assertThat(ActiveHospitalSession.get(request)).isNull();
        verify(onlineSessionRegistry, never()).register(anyString(), any(), anyString(), anyString());
    }

    @Test
    void loginResolvesDeptNameFromStaffProfile() {
        user.setStaffId(5001L);
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(null);
        StaffDeptProvider staffProvider = mock(StaffDeptProvider.class);
        DeptInfoProvider deptProvider = mock(DeptInfoProvider.class);
        when(staffDeptProvider.getIfAvailable()).thenReturn(staffProvider);
        when(deptInfoProvider.getIfAvailable()).thenReturn(deptProvider);
        when(staffProvider.findDeptIdByStaffId(5001L)).thenReturn(7001L);
        when(deptProvider.findNameById(7001L)).thenReturn("检验科");

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse());

        assertThat(snapshot.deptName()).isEqualTo("检验科");
    }

    @Test
    void loginWithoutStaffProfileHasNoDeptName() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(null);

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse());

        assertThat(snapshot.deptName()).isNull();
    }

    @Test
    void loginWithoutHospitalKeepsUserDefaultHospital() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(securitySnapshotService.loadLoginUser(USER_ID)).thenReturn(loginUser());
        when(hospitalInfoProvider.getIfAvailable()).thenReturn(null);
        MockHttpServletRequest request = new MockHttpServletRequest();

        UserSnapshotVO snapshot = authService.login(new LoginRequest(USERNAME, RAW_PASSWORD), request,
                new MockHttpServletResponse());

        assertThat(snapshot.defaultHospitalId()).isEqualTo(10L);
        assertThat(ActiveHospitalSession.get(request)).isNull();
    }

    @Test
    void lockedAccountRejectsEvenWithCorrectPassword() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(900L);

        assertThatThrownBy(() -> authService.login(new LoginRequest(USERNAME, RAW_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOf(BizException.class)
                .hasMessage("账号锁定 15 分钟");
        verify(userMapper, never()).selectOne(any());
        verify(auditLogService).record(USERNAME, "auth:login", "user", null,
                AuditRecord.AuditResult.FAILURE, "账号锁定 15 分钟");
    }

    @Test
    void reachingFailureThresholdReportsLock() {
        when(loginLockService.remainingLockSeconds(USERNAME)).thenReturn(0L, 600L);
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login(new LoginRequest(USERNAME, WRONG_PASSWORD),
                new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOf(BizException.class)
                .hasMessage("账号锁定 10 分钟");
        verify(loginLockService).recordFailure(USERNAME);
    }

    @Test
    void logoutInvalidatesServerSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = (MockHttpSession) request.getSession(true);

        authService.logout(request);

        assertThat(session.isInvalid()).isTrue();
        verify(onlineSessionRegistry).remove(session.getId());
    }

    private static LoginUser loginUser() {
        return new LoginUser(USER_ID, USERNAME, "测试员", List.of("nurse"), List.of("system:user:list"),
                List.of("ROLE_nurse", "system:user:list"), List.of(10L, 20L), 10L);
    }
}
