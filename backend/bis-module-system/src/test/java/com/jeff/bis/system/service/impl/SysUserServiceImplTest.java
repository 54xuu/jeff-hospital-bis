package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.entity.SysUserHospitalDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRolePermissionMapper;
import com.jeff.bis.system.mapper.SysUserHospitalMapper;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.GrantGuard;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.service.LoginLockService;
import com.jeff.bis.system.service.UserHospitalService;
import com.jeff.bis.system.vo.SysUserSaveRequest;
import com.jeff.bis.system.vo.SysUserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 用户管理写操作接入授权上限守卫的单元测试（守卫为真实实现，Mapper 与当前用户为 Mock）。
 */
@ExtendWith(MockitoExtension.class)
class SysUserServiceImplTest {

    private static final Long ROLE_SUPER = 900L;
    private static final Long ROLE_NURSE = 902L;
    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;
    private static final Long MANAGER_ID = 1L;
    private static final Long ADMIN_ID = 2L;
    private static final Long STAFF_ID = 3L;
    private static final String PASSWORD = "Passw0rd!";

    private static final List<String> MANAGER_PERMISSIONS =
            List.of("system:user:save", "system:role:save", "patient:list");

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private SysRoleMapper roleMapper;
    @Mock
    private SysRolePermissionMapper rolePermissionMapper;
    @Mock
    private SysUserRoleMapper userRoleMapper;
    @Mock
    private SysUserHospitalMapper userHospitalMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private UserHospitalService userHospitalService;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private LoginLockService loginLockService;
    @Mock
    private AuthorizationSnapshotCache snapshotCache;
    @Mock
    private PasswordManager passwordManager;

    private SysUserServiceImpl service;

    @BeforeEach
    void setUp() {
        // Lambda 更新条件需要实体表信息缓存，纯单元测试下手动初始化
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), SysUserDO.class);
        GrantGuard grantGuard = new GrantGuard(roleMapper, rolePermissionMapper, userRoleMapper,
                userHospitalMapper, currentUserService);
        service = new SysUserServiceImpl(userMapper, roleMapper, userRoleMapper, userHospitalMapper,
                passwordEncoder, currentUserService, userHospitalService, auditLogService, loginLockService,
                grantGuard, snapshotCache, passwordManager);
    }

    @Test
    void createRejectsGrantingSuperAdminRoleForNonSuperAdmin() {
        asManager();
        when(roleMapper.selectList(any())).thenReturn(List.of(role(ROLE_SUPER, "super_admin")));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_SUPER, "*:*:*")));

        SysUserSaveRequest request = request(null, "newbie", List.of("super_admin"), List.of(HOSPITAL_A));

        assertForbidden(() -> service.create(request));
        verify(userMapper).selectCount(any());
        verifyNoMoreInteractions(userMapper);
        verifyNoInteractions(userRoleMapper, userHospitalMapper, passwordEncoder);
    }

    @Test
    void createRejectsHospitalOutsideOwnScopeForNonSuperAdmin() {
        asManager();
        when(roleMapper.selectList(any())).thenReturn(List.of(role(ROLE_NURSE, "nurse")));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_NURSE, "patient:list")));

        SysUserSaveRequest request = request(null, "newbie", List.of("nurse"), List.of(HOSPITAL_B));

        assertForbidden(() -> service.create(request));
        verifyNoInteractions(userRoleMapper, userHospitalMapper, passwordEncoder);
    }

    @Test
    void bindingToMissingHospitalIsRejected() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        doThrow(new BizException(ErrorCode.NOT_FOUND, "医院不存在或已删除"))
                .when(userHospitalService).assertHospitalAccess(HOSPITAL_B);

        assertThatThrownBy(() -> service.create(request(null, "nurse1", List.of(), List.of(HOSPITAL_B))))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.NOT_FOUND.getHttpStatus()));
        verify(userMapper, never()).insert(any(SysUserDO.class));
        verifyNoInteractions(userHospitalMapper);
    }

    @Test
    void updateRejectsSelfEscalationToSuperAdminRole() {
        asManager();
        when(userMapper.selectById(MANAGER_ID)).thenReturn(user(MANAGER_ID, "manager"));
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole(MANAGER_ID, ROLE_NURSE)));
        // 第一次查询只返回该用户所绑角色的权限（校验是否可管理），第二次返回全部角色的权限（校验角色是否可授予）
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_NURSE, "patient:list")))
                .thenReturn(List.of(permission(ROLE_NURSE, "patient:list"), permission(ROLE_SUPER, "*:*:*")));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of(hospital(MANAGER_ID, HOSPITAL_A)));
        when(roleMapper.selectList(any())).thenReturn(List.of(role(ROLE_SUPER, "super_admin")));

        SysUserSaveRequest request = request(MANAGER_ID, "manager", List.of("super_admin"), List.of(HOSPITAL_A));

        assertForbidden(() -> service.update(MANAGER_ID, request));
        verify(userMapper).selectById(MANAGER_ID);
        verify(userMapper).selectCount(any());
        verifyNoMoreInteractions(userMapper);
    }

    @Test
    void resetPasswordRejectsUserWithMorePrivileges() {
        asManager();
        when(userMapper.selectById(ADMIN_ID)).thenReturn(user(ADMIN_ID, "admin"));
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole(ADMIN_ID, ROLE_SUPER)));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_SUPER, "*:*:*")));

        assertForbidden(() -> service.resetPassword(ADMIN_ID, PASSWORD));
        verify(userMapper).selectById(ADMIN_ID);
        verifyNoMoreInteractions(userMapper);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void deleteRejectsUserBoundToHospitalOutsideOwnScope() {
        asManager();
        when(userMapper.selectById(STAFF_ID)).thenReturn(user(STAFF_ID, "staff"));
        when(userRoleMapper.selectList(any())).thenReturn(List.of());
        when(userHospitalMapper.selectList(any())).thenReturn(List.of(hospital(STAFF_ID, HOSPITAL_B)));

        assertForbidden(() -> service.delete(STAFF_ID));
        verify(userMapper).selectById(STAFF_ID);
        verifyNoMoreInteractions(userMapper);
    }

    @Test
    void updateStatusRejectsUserWithMorePrivileges() {
        asManager();
        when(userMapper.selectById(ADMIN_ID)).thenReturn(user(ADMIN_ID, "admin"));
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole(ADMIN_ID, ROLE_SUPER)));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_SUPER, "*:*:*")));

        assertForbidden(() -> service.updateStatus(ADMIN_ID, 0));
        verify(userMapper).selectById(ADMIN_ID);
        verifyNoMoreInteractions(userMapper);
    }

    @Test
    void superAdminCanCreateUserWithSuperAdminRole() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        when(currentUserService.requireCurrentUser()).thenReturn(loginUser(ADMIN_ID, "admin", List.of("*:*:*"),
                List.of(HOSPITAL_A, HOSPITAL_B)));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(roleMapper.selectList(any())).thenReturn(List.of(role(ROLE_SUPER, "super_admin")));
        when(userMapper.insert(any(SysUserDO.class))).thenAnswer(invocation -> {
            SysUserDO entity = invocation.getArgument(0);
            entity.setId(99L);
            return 1;
        });

        SysUserVO created = service.create(request(null, "newadmin", List.of("super_admin"), List.of(HOSPITAL_B)));

        assertThat(created.roleCodes()).containsExactly("super_admin");
        assertThat(created.hospitalIds()).containsExactly(HOSPITAL_B);
        verify(userRoleMapper).insert(any(SysUserRoleDO.class));
        verify(userHospitalMapper).insert(any(SysUserHospitalDO.class));
    }

    @Test
    void nonSuperAdminCanCreateUserWithinOwnScope() {
        asManager();
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(roleMapper.selectList(any())).thenReturn(List.of(role(ROLE_NURSE, "nurse")));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_NURSE, "patient:list")));
        when(userMapper.insert(any(SysUserDO.class))).thenAnswer(invocation -> {
            SysUserDO entity = invocation.getArgument(0);
            entity.setId(99L);
            return 1;
        });

        SysUserVO created = service.create(request(null, "nurse1", List.of("nurse"), List.of(HOSPITAL_A)));

        assertThat(created.roleCodes()).containsExactly("nurse");
        verify(userRoleMapper).insert(any(SysUserRoleDO.class));
        verify(userHospitalMapper).insert(any(SysUserHospitalDO.class));
    }

    @Test
    void updateEvictsAuthorizationSnapshotOfTheEditedUser() {
        asSuperAdmin();
        when(userMapper.selectById(STAFF_ID)).thenReturn(user(STAFF_ID, "staff"));
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(roleMapper.selectList(any())).thenReturn(List.of(role(ROLE_NURSE, "nurse")));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of());

        service.update(STAFF_ID, new SysUserSaveRequest(STAFF_ID, "staff", "测试用户", null, 1, null, null,
                List.of("nurse"), List.of(HOSPITAL_A), null));

        // 角色与授权医院都在 update 中变更：失效该用户的授权快照
        verify(snapshotCache).evictUser(STAFF_ID);
    }

    @Test
    void deleteEvictsAuthorizationSnapshot() {
        asSuperAdmin();
        when(userMapper.selectById(STAFF_ID)).thenReturn(user(STAFF_ID, "staff"));

        service.delete(STAFF_ID);

        verify(snapshotCache).evictUser(STAFF_ID);
    }

    @Test
    void updateStatusEvictsAuthorizationSnapshot() {
        asSuperAdmin();
        when(userMapper.selectById(STAFF_ID)).thenReturn(user(STAFF_ID, "staff"));

        service.updateStatus(STAFF_ID, 0);

        verify(snapshotCache).evictUser(STAFF_ID);
    }

    @Test
    void failedUpdateDoesNotEvictAuthorizationSnapshot() {
        asSuperAdmin();
        when(userMapper.selectById(STAFF_ID)).thenReturn(user(STAFF_ID, "staff"));
        when(userMapper.selectCount(any())).thenReturn(1L);

        // 用户名冲突（409）：变更没有发生，不应失效授权快照
        assertThatThrownBy(() -> service.update(STAFF_ID, new SysUserSaveRequest(STAFF_ID, "staff", "测试用户", null,
                1, null, null, List.of("nurse"), List.of(HOSPITAL_A), null)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.CONFLICT.getHttpStatus()));
        verifyNoInteractions(snapshotCache);
    }

    // ---------- 辅助方法 ----------

    private void asSuperAdmin() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        // 校验失败时不会读到当前用户，因此不强制该桩被使用
        lenient().when(currentUserService.requireCurrentUser())
                .thenReturn(loginUser(ADMIN_ID, "admin", List.of("*:*:*"), List.of(HOSPITAL_A)));
    }

    private void asManager() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        when(currentUserService.requireCurrentUser())
                .thenReturn(loginUser(MANAGER_ID, "manager", MANAGER_PERMISSIONS, List.of(HOSPITAL_A)));
    }

    private static SysUserSaveRequest request(Long id, String username, List<String> roleCodes,
                                              List<Long> hospitalIds) {
        return new SysUserSaveRequest(id, username, "测试用户", null, 1, null, PASSWORD, roleCodes, hospitalIds, null);
    }

    private static LoginUser loginUser(Long userId, String username, List<String> permissions,
                                       List<Long> hospitalIds) {
        return new LoginUser(userId, username, username, List.of("role"), permissions, permissions, hospitalIds,
                hospitalIds.isEmpty() ? null : hospitalIds.get(0));
    }

    private static void assertForbidden(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
    }

    private static SysUserDO user(Long id, String username) {
        SysUserDO user = new SysUserDO();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username);
        user.setStatus(1);
        return user;
    }

    private static SysRoleDO role(Long id, String code) {
        SysRoleDO role = new SysRoleDO();
        role.setId(id);
        role.setCode(code);
        role.setName(code);
        return role;
    }

    private static SysRolePermissionDO permission(Long roleId, String code) {
        SysRolePermissionDO relation = new SysRolePermissionDO();
        relation.setRoleId(roleId);
        relation.setPermissionCode(code);
        return relation;
    }

    private static SysUserRoleDO userRole(Long userId, Long roleId) {
        SysUserRoleDO relation = new SysUserRoleDO();
        relation.setUserId(userId);
        relation.setRoleId(roleId);
        return relation;
    }

    private static SysUserHospitalDO hospital(Long userId, Long hospitalId) {
        SysUserHospitalDO relation = new SysUserHospitalDO();
        relation.setUserId(userId);
        relation.setHospitalId(hospitalId);
        return relation;
    }
}
