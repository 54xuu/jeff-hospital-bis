package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysPermissionDO;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import com.jeff.bis.system.mapper.SysPermissionMapper;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRolePermissionMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.GrantGuard;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.vo.GrantableVO;
import com.jeff.bis.system.vo.SysRoleSaveRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 角色管理写操作接入授权上限守卫的单元测试（守卫为真实实现，Mapper 与当前用户为 Mock）。
 */
@ExtendWith(MockitoExtension.class)
class SysRoleServiceImplTest {

    private static final Long ROLE_SUPER = 900L;
    private static final Long ROLE_AUDITOR = 901L;
    private static final Long ROLE_NURSE = 902L;
    private static final Long MANAGER_ID = 1L;
    private static final Long ADMIN_ID = 2L;

    /** 院区管理员自身权限：不含审计查看、不含全权限码 */
    private static final List<String> MANAGER_PERMISSIONS =
            List.of("system:role:save", "system:role:list", "patient:list");

    @Mock
    private SysRoleMapper roleMapper;
    @Mock
    private SysRolePermissionMapper rolePermissionMapper;
    @Mock
    private SysUserRoleMapper userRoleMapper;
    @Mock
    private SysPermissionMapper permissionMapper;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private AuthorizationSnapshotCache snapshotCache;

    private SysRoleServiceImpl service;

    @BeforeEach
    void setUp() {
        // Lambda 更新条件需要实体表信息缓存，纯单元测试下手动初始化
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), SysRoleDO.class);
        GrantGuard grantGuard = new GrantGuard(roleMapper, rolePermissionMapper, userRoleMapper, null,
                currentUserService);
        service = new SysRoleServiceImpl(roleMapper, rolePermissionMapper, userRoleMapper, permissionMapper,
                currentUserService, auditLogService, grantGuard, snapshotCache);
    }

    @Test
    void createRejectsWildcardPermissionForNonSuperAdmin() {
        asManager();

        SysRoleSaveRequest request = request(null, "auditor", List.of("*:*:*"));

        assertForbidden(() -> service.create(request));
        verify(roleMapper).selectCount(any());
        verifyNoMoreInteractions(roleMapper);
        verifyNoInteractions(permissionMapper, rolePermissionMapper);
    }

    @Test
    void createRejectsPermissionBeyondOwnForNonSuperAdmin() {
        asManager();

        SysRoleSaveRequest request = request(null, "auditor", List.of("patient:list", "system:audit:list"));

        assertForbidden(() -> service.create(request));
        verifyNoInteractions(permissionMapper, rolePermissionMapper);
    }

    @Test
    void createAcceptsPermissionsWithinOwnForNonSuperAdmin() {
        asManager();
        when(permissionMapper.selectList(any())).thenReturn(List.of(catalog("patient:list", "患者查看", "patient")));

        SysRoleSaveRequest request = request(null, "nurse", List.of("patient:list"));

        assertThat(service.create(request).permissions()).containsExactly("patient:list");
        verify(roleMapper).insert(any(SysRoleDO.class));
        verify(rolePermissionMapper).insert(any(SysRolePermissionDO.class));
    }

    @Test
    void updateRejectsEditingBuiltInSuperAdminRoleForNonSuperAdmin() {
        asManager();
        when(roleMapper.selectById(ROLE_SUPER)).thenReturn(role(ROLE_SUPER, "super_admin"));

        SysRoleSaveRequest request = request(ROLE_SUPER, "super_admin", List.of("patient:list"));

        assertForbidden(() -> service.update(ROLE_SUPER, request));
        verify(roleMapper).selectById(ROLE_SUPER);
        verifyNoMoreInteractions(roleMapper);
        verifyNoInteractions(permissionMapper, rolePermissionMapper);
    }

    @Test
    void updateRejectsAddingPermissionBeyondOwn() {
        asManager();
        when(roleMapper.selectById(ROLE_NURSE)).thenReturn(role(ROLE_NURSE, "nurse"));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_NURSE, "patient:list")));

        SysRoleSaveRequest request = request(ROLE_NURSE, "nurse", List.of("patient:list", "system:audit:list"));

        assertForbidden(() -> service.update(ROLE_NURSE, request));
        verifyNoInteractions(permissionMapper);
    }

    @Test
    void deleteRejectsRoleWithPermissionsBeyondOwn() {
        asManager();
        when(roleMapper.selectById(ROLE_AUDITOR)).thenReturn(role(ROLE_AUDITOR, "auditor"));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_AUDITOR, "system:audit:list")));

        assertForbidden(() -> service.delete(ROLE_AUDITOR));
        verify(roleMapper).selectById(ROLE_AUDITOR);
        verifyNoMoreInteractions(roleMapper);
        verifyNoInteractions(userRoleMapper);
    }

    @Test
    void grantableHidesBuiltInRoleAndPermissionsBeyondOwn() {
        asManager();
        when(roleMapper.selectList(any())).thenReturn(List.of(
                role(ROLE_SUPER, "super_admin"), role(ROLE_AUDITOR, "auditor"), role(ROLE_NURSE, "nurse")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(
                permission(ROLE_SUPER, "*:*:*"),
                permission(ROLE_AUDITOR, "system:audit:list"),
                permission(ROLE_NURSE, "patient:list")));
        when(permissionMapper.selectList(any())).thenReturn(List.of(
                catalog("*:*:*", "全部权限", "system"),
                catalog("system:audit:list", "审计查看", "system"),
                catalog("patient:list", "患者查看", "patient")));

        GrantableVO grantable = service.grantable();

        assertThat(grantable.superAdmin()).isFalse();
        assertThat(grantable.roles()).extracting(GrantableVO.GrantableRole::code).containsExactly("nurse");
        assertThat(grantable.permissions()).extracting(GrantableVO.GrantablePermission::code)
                .containsExactly("patient:list");
    }

    @Test
    void superAdminSeesEverythingGrantable() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        when(roleMapper.selectList(any())).thenReturn(List.of(
                role(ROLE_SUPER, "super_admin"), role(ROLE_AUDITOR, "auditor")));
        when(permissionMapper.selectList(any())).thenReturn(List.of(
                catalog("*:*:*", "全部权限", "system"),
                catalog("system:audit:list", "审计查看", "system")));

        GrantableVO grantable = service.grantable();

        assertThat(grantable.superAdmin()).isTrue();
        assertThat(grantable.roles()).extracting(GrantableVO.GrantableRole::code)
                .containsExactly("super_admin", "auditor");
        assertThat(grantable.permissions()).extracting(GrantableVO.GrantablePermission::code)
                .containsExactly("*:*:*", "system:audit:list");
    }

    @Test
    void superAdminCanCreateRoleWithWildcardPermission() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        when(currentUserService.requireCurrentUser())
                .thenReturn(loginUser(ADMIN_ID, "admin", List.of("*:*:*")));
        when(permissionMapper.selectList(any())).thenReturn(List.of(catalog("*:*:*", "全部权限", "system")));

        SysRoleSaveRequest request = request(null, "root2", List.of("*:*:*"));

        assertThat(service.create(request).permissions()).containsExactly("*:*:*");
        verify(roleMapper).insert(any(SysRoleDO.class));
        verify(rolePermissionMapper).insert(any(SysRolePermissionDO.class));
    }

    @Test
    void updateEvictsAuthorizationSnapshotsOfUsersHoldingTheRole() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        when(currentUserService.requireCurrentUser())
                .thenReturn(loginUser(ADMIN_ID, "admin", List.of("*:*:*")));
        when(roleMapper.selectById(ROLE_NURSE)).thenReturn(role(ROLE_NURSE, "nurse"));
        when(permissionMapper.selectList(any()))
                .thenReturn(List.of(catalog("patient:list", "患者查看", "patient")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of());

        service.update(ROLE_NURSE, request(ROLE_NURSE, "nurse", List.of("patient:list")));

        // 收回或授予权限后，持有该角色的用户下一个请求必须按新权限判断
        verify(snapshotCache).evictRole(ROLE_NURSE);
    }

    @Test
    void deleteEvictsAuthorizationSnapshotsOfUsersHoldingTheRole() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);
        when(roleMapper.selectById(ROLE_NURSE)).thenReturn(role(ROLE_NURSE, "nurse"));
        when(userRoleMapper.selectCount(any())).thenReturn(0L);

        service.delete(ROLE_NURSE);

        verify(snapshotCache).evictRole(ROLE_NURSE);
    }

    // ---------- 辅助方法 ----------

    private void asManager() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        // 内置超级管理员角色在读取当前用户之前即被拦截，因此不强制该桩被使用
        lenient().when(currentUserService.requireCurrentUser())
                .thenReturn(loginUser(MANAGER_ID, "manager", MANAGER_PERMISSIONS));
    }

    private static SysRoleSaveRequest request(Long id, String code, List<String> permissions) {
        return new SysRoleSaveRequest(id, code, "测试角色", 1, null, permissions);
    }

    private static LoginUser loginUser(Long userId, String username, List<String> permissions) {
        return new LoginUser(userId, username, username, List.of("role"), permissions, permissions, List.of(),
                null);
    }

    private static void assertForbidden(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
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

    private static SysPermissionDO catalog(String code, String name, String module) {
        SysPermissionDO item = new SysPermissionDO();
        item.setCode(code);
        item.setName(name);
        item.setModule(module);
        return item;
    }
}
