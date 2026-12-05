package com.jeff.bis.system.security;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import com.jeff.bis.system.entity.SysUserHospitalDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRolePermissionMapper;
import com.jeff.bis.system.mapper.SysUserHospitalMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 授权上限守卫单元测试：非超级管理员的授权不得超出自身权限与医院范围，越权一律 403。
 */
@ExtendWith(MockitoExtension.class)
class GrantGuardTest {

    private static final Long ROLE_SUPER = 900L;
    private static final Long ROLE_AUDITOR = 901L;
    private static final Long ROLE_NURSE = 902L;
    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;
    private static final Long MANAGER_ID = 1L;
    private static final Long ADMIN_ID = 2L;
    private static final Long STAFF_ID = 3L;

    /** 院区管理员自身权限：不含审计查看、不含全权限码 */
    private static final List<String> MANAGER_PERMISSIONS =
            List.of("system:user:save", "system:role:save", "patient:list");

    @Mock
    private SysRoleMapper roleMapper;
    @Mock
    private SysRolePermissionMapper rolePermissionMapper;
    @Mock
    private SysUserRoleMapper userRoleMapper;
    @Mock
    private SysUserHospitalMapper userHospitalMapper;
    @Mock
    private CurrentUserService currentUserService;

    private GrantGuard guard;

    @BeforeEach
    void setUp() {
        guard = new GrantGuard(roleMapper, rolePermissionMapper, userRoleMapper, userHospitalMapper,
                currentUserService);
    }

    // ---------- 提权用例：应全部拒绝 ----------

    @Test
    void nonSuperAdminCannotGrantBuiltInSuperAdminRole() {
        asManager();
        stubRolesAndPermissions();

        assertForbidden(() -> guard.assertRolesGrantable(List.of("super_admin")));
    }

    @Test
    void nonSuperAdminCannotGrantRoleWhosePermissionsExceedOwn() {
        asManager();
        stubRolesAndPermissions();

        assertForbidden(() -> guard.assertRolesGrantable(List.of("nurse", "auditor")));
    }

    @Test
    void nonSuperAdminCannotGrantWildcardPermission() {
        asManager();

        assertForbidden(() -> guard.assertPermissionsGrantable(List.of("*:*:*")));
    }

    @Test
    void nonSuperAdminCannotGrantPermissionBeyondOwn() {
        asManager();

        assertForbidden(() -> guard.assertPermissionsGrantable(List.of("patient:list", "system:audit:list")));
    }

    @Test
    void nonSuperAdminCannotEditBuiltInSuperAdminRole() {
        asManager();

        assertForbidden(() -> guard.assertRoleEditable(role(ROLE_SUPER, "super_admin")));
        verifyNoInteractions(rolePermissionMapper);
    }

    @Test
    void nonSuperAdminCannotEditRoleWithPermissionsBeyondOwn() {
        asManager();
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_AUDITOR, "system:audit:list")));

        assertForbidden(() -> guard.assertRoleEditable(role(ROLE_AUDITOR, "auditor")));
    }

    @Test
    void nonSuperAdminCannotManageSuperAdminUser() {
        asManager();
        when(userRoleMapper.selectList(any()))
                .thenReturn(List.of(userRole(ADMIN_ID, ROLE_SUPER)));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_SUPER, "*:*:*")));

        assertForbidden(() -> guard.assertUserManageable(ADMIN_ID));
        verifyNoInteractions(userHospitalMapper);
    }

    @Test
    void nonSuperAdminCannotManageUserBoundToHospitalOutsideOwnScope() {
        asManager();
        when(userRoleMapper.selectList(any())).thenReturn(List.of());
        when(userHospitalMapper.selectList(any()))
                .thenReturn(List.of(userHospital(STAFF_ID, HOSPITAL_B)));

        assertForbidden(() -> guard.assertUserManageable(STAFF_ID));
    }

    @Test
    void nonSuperAdminCannotGrantHospitalOutsideOwnScope() {
        asManager();

        assertForbidden(() -> guard.assertHospitalsGrantable(List.of(HOSPITAL_A, HOSPITAL_B)));
    }

    // ---------- 合法操作：应全部放行 ----------

    @Test
    void nonSuperAdminCanGrantRoleWithinOwnPermissions() {
        asManager();
        stubRolesAndPermissions();

        assertThatCode(() -> guard.assertRolesGrantable(List.of("nurse")))
                .doesNotThrowAnyException();
        assertThatCode(() -> guard.assertPermissionsGrantable(List.of("patient:list")))
                .doesNotThrowAnyException();
        assertThatCode(() -> guard.assertHospitalsGrantable(List.of(HOSPITAL_A)))
                .doesNotThrowAnyException();
    }

    @Test
    void nonSuperAdminCanManageUserWithinOwnScope() {
        asManager();
        when(userRoleMapper.selectList(any()))
                .thenReturn(List.of(userRole(STAFF_ID, ROLE_NURSE)));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_NURSE, "patient:list")));
        when(userHospitalMapper.selectList(any()))
                .thenReturn(List.of(userHospital(STAFF_ID, HOSPITAL_A)));

        assertThatCode(() -> guard.assertUserManageable(STAFF_ID)).doesNotThrowAnyException();
    }

    @Test
    void nonSuperAdminCanManageSelf() {
        asManager();
        when(userRoleMapper.selectList(any()))
                .thenReturn(List.of(userRole(MANAGER_ID, ROLE_NURSE)));
        when(rolePermissionMapper.selectList(any()))
                .thenReturn(List.of(permission(ROLE_NURSE, "patient:list")));
        when(userHospitalMapper.selectList(any()))
                .thenReturn(List.of(userHospital(MANAGER_ID, HOSPITAL_A)));

        assertThatCode(() -> guard.assertUserManageable(MANAGER_ID)).doesNotThrowAnyException();
    }

    @Test
    void grantableRolesOnlyContainRolesWithinOwnPermissions() {
        asManager();
        stubRolesAndPermissions();

        assertThat(guard.grantableRoles()).extracting(SysRoleDO::getCode).containsExactly("nurse");
    }

    @Test
    void superAdminIsNotRestricted() {
        when(currentUserService.isSuperAdmin()).thenReturn(true);

        assertThatCode(() -> guard.assertRolesGrantable(List.of("super_admin"))).doesNotThrowAnyException();
        assertThatCode(() -> guard.assertPermissionsGrantable(List.of("*:*:*"))).doesNotThrowAnyException();
        assertThatCode(() -> guard.assertHospitalsGrantable(List.of(HOSPITAL_B))).doesNotThrowAnyException();
        assertThatCode(() -> guard.assertUserManageable(ADMIN_ID)).doesNotThrowAnyException();
        assertThatCode(() -> guard.assertRoleEditable(role(ROLE_SUPER, "super_admin"))).doesNotThrowAnyException();
        verifyNoInteractions(roleMapper, rolePermissionMapper, userRoleMapper, userHospitalMapper);
    }

    // ---------- 辅助方法 ----------

    private void asManager() {
        when(currentUserService.isSuperAdmin()).thenReturn(false);
        // 部分用例在读取当前用户之前即被内置角色编码拦截，因此不强制该桩被使用
        lenient().when(currentUserService.requireCurrentUser()).thenReturn(
                new LoginUser(MANAGER_ID, "manager", "院区管理员", List.of("hospital_admin"), MANAGER_PERMISSIONS,
                        MANAGER_PERMISSIONS, List.of(HOSPITAL_A), HOSPITAL_A));
    }

    private void stubRolesAndPermissions() {
        when(roleMapper.selectList(any())).thenReturn(List.of(
                role(ROLE_SUPER, "super_admin"), role(ROLE_AUDITOR, "auditor"), role(ROLE_NURSE, "nurse")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(
                permission(ROLE_SUPER, "*:*:*"),
                permission(ROLE_AUDITOR, "system:audit:list"),
                permission(ROLE_NURSE, "patient:list")));
    }

    private static void assertForbidden(ThrowingCallable callable) {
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

    private static SysUserRoleDO userRole(Long userId, Long roleId) {
        SysUserRoleDO relation = new SysUserRoleDO();
        relation.setUserId(userId);
        relation.setRoleId(roleId);
        return relation;
    }

    private static SysUserHospitalDO userHospital(Long userId, Long hospitalId) {
        SysUserHospitalDO relation = new SysUserHospitalDO();
        relation.setUserId(userId);
        relation.setHospitalId(hospitalId);
        return relation;
    }
}
