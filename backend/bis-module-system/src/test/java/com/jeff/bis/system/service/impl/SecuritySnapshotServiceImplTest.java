package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysPermissionDO;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.entity.SysUserHospitalDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysPermissionMapper;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRolePermissionMapper;
import com.jeff.bis.system.mapper.SysUserHospitalMapper;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.security.LoginUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 登录用户授权快照单元测试：角色、权限码、授权医院与超级管理员权限展开。
 */
@ExtendWith(MockitoExtension.class)
class SecuritySnapshotServiceImplTest {

    private static final Long USER_ID = 1001L;
    private static final Long ROLE_ID = 2001L;
    private static final int STATUS_ENABLED = 1;
    private static final int STATUS_DISABLED = 0;

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private SysUserRoleMapper userRoleMapper;
    @Mock
    private SysRoleMapper roleMapper;
    @Mock
    private SysRolePermissionMapper rolePermissionMapper;
    @Mock
    private SysUserHospitalMapper userHospitalMapper;
    @Mock
    private SysPermissionMapper permissionMapper;

    private SecuritySnapshotServiceImpl securitySnapshotService;

    @BeforeEach
    void setUp() {
        securitySnapshotService = new SecuritySnapshotServiceImpl(userMapper, userRoleMapper, roleMapper,
                rolePermissionMapper, userHospitalMapper, permissionMapper);
    }

    @Test
    void loadsRolesPermissionsAndAuthorizedHospitals() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED));
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole()));
        when(roleMapper.selectList(any())).thenReturn(List.of(role("nurse")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(rolePermission("system:user:list")));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of(userHospital(30L), userHospital(20L)));

        LoginUser loginUser = securitySnapshotService.loadLoginUser(USER_ID);

        assertThat(loginUser.getUserId()).isEqualTo(USER_ID);
        assertThat(loginUser.getRoleCodes()).containsExactly("nurse");
        assertThat(loginUser.getPermissions()).containsExactly("system:user:list");
        assertThat(loginUser.getAuthorityCodes()).containsExactlyInAnyOrder("ROLE_nurse", "system:user:list");
        assertThat(loginUser.getHospitalIds()).containsExactly(30L, 20L);
        assertThat(loginUser.getDefaultHospitalId()).isEqualTo(30L);
        assertThat(loginUser.isSuperAdmin()).isFalse();
    }

    @Test
    void superAdminExpandsPermissionCatalog() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED));
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole()));
        when(roleMapper.selectList(any())).thenReturn(List.of(role("super_admin")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(rolePermission("*:*:*")));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of());
        when(permissionMapper.selectList(any())).thenReturn(List.of(
                permission("*:*:*"), permission("system:user:list"), permission("system:audit:list")));

        LoginUser loginUser = securitySnapshotService.loadLoginUser(USER_ID);

        assertThat(loginUser.isSuperAdmin()).isTrue();
        assertThat(loginUser.getAuthorityCodes())
                .contains("ROLE_super_admin", "*:*:*", "system:user:list", "system:audit:list");
        assertThat(loginUser.getDefaultHospitalId()).isNull();
    }

    @Test
    void disabledUserIsRejected() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_DISABLED));

        assertThatThrownBy(() -> securitySnapshotService.loadLoginUser(USER_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.UNAUTHORIZED.getHttpStatus()));
    }

    @Test
    void deletedUserIsRejected() {
        when(userMapper.selectById(USER_ID)).thenReturn(null);

        assertThatThrownBy(() -> securitySnapshotService.loadLoginUser(USER_ID))
                .isInstanceOf(BizException.class);
    }

    private static SysUserDO user(int status) {
        SysUserDO user = new SysUserDO();
        user.setId(USER_ID);
        user.setUsername("tester");
        user.setDisplayName("测试员");
        user.setStatus(status);
        return user;
    }

    private static SysUserRoleDO userRole() {
        SysUserRoleDO relation = new SysUserRoleDO();
        relation.setUserId(USER_ID);
        relation.setRoleId(ROLE_ID);
        return relation;
    }

    private static SysRoleDO role(String code) {
        SysRoleDO role = new SysRoleDO();
        role.setId(ROLE_ID);
        role.setCode(code);
        role.setStatus(STATUS_ENABLED);
        return role;
    }

    private static SysRolePermissionDO rolePermission(String code) {
        SysRolePermissionDO relation = new SysRolePermissionDO();
        relation.setRoleId(ROLE_ID);
        relation.setPermissionCode(code);
        return relation;
    }

    private static SysUserHospitalDO userHospital(Long hospitalId) {
        SysUserHospitalDO relation = new SysUserHospitalDO();
        relation.setUserId(USER_ID);
        relation.setHospitalId(hospitalId);
        return relation;
    }

    private static SysPermissionDO permission(String code) {
        SysPermissionDO permission = new SysPermissionDO();
        permission.setCode(code);
        permission.setName(code);
        permission.setModule("system");
        return permission;
    }
}
