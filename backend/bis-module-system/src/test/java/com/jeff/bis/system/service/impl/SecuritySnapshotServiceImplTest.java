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
import com.jeff.bis.system.security.OrgScope;
import com.jeff.bis.system.security.OrgScopeCalculator;
import com.jeff.bis.system.spi.DeptScopeProvider;
import com.jeff.bis.system.spi.StaffDeptProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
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
    @Mock
    private OrgScopeCalculator orgScopeCalculator;
    @Mock
    private ObjectProvider<StaffDeptProvider> staffDeptProvider;
    @Mock
    private ObjectProvider<DeptScopeProvider> deptScopeProvider;

    private AuthorizationSnapshotCache snapshotCache;

    private SecuritySnapshotServiceImpl securitySnapshotService;

    @BeforeEach
    void setUp() {
        snapshotCache = new AuthorizationSnapshotCache(userRoleMapper);
        securitySnapshotService = new SecuritySnapshotServiceImpl(userMapper, userRoleMapper, roleMapper,
                rolePermissionMapper, userHospitalMapper, permissionMapper, snapshotCache, orgScopeCalculator,
                staffDeptProvider, deptScopeProvider);
        // 本测试聚焦快照读取与缓存；范围计算单独由 OrgScopeCalculatorTest 覆盖
        lenient().when(orgScopeCalculator.calculate(any(), any())).thenAnswer(invocation ->
                new OrgScope(invocation.getArgument(1), List.of(), false));
    }

    @Test
    void authorizationIsLoadedOnceAcrossTwentyRequests() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED));
        stubAuthorization("system:user:list");

        for (int i = 0; i < 20; i++) {
            LoginUser loginUser = securitySnapshotService.loadLoginUser(USER_ID);
            assertThat(loginUser.getPermissions()).containsExactly("system:user:list");
            assertThat(loginUser.getHospitalIds()).containsExactly(30L);
        }

        // 授权部分（角色、角色权限、医院绑定）20 个请求只加载 1 次
        verify(userRoleMapper, times(1)).selectList(any());
        verify(roleMapper, times(1)).selectList(any());
        verify(rolePermissionMapper, times(1)).selectList(any());
        verify(userHospitalMapper, times(1)).selectList(any());
        // 用户行每个请求实时读取：停用与删除不依赖缓存失效
        verify(userMapper, times(20)).selectById(USER_ID);
    }

    @Test
    void disabledUserIsRejectedImmediatelyWhileAuthorizationIsCached() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED), user(STATUS_DISABLED));
        stubAuthorization("system:user:list");
        assertThat(securitySnapshotService.loadLoginUser(USER_ID).getPermissions()).hasSize(1);

        // 没有任何失效调用：停用在下一个请求立即生效
        assertThatThrownBy(() -> securitySnapshotService.loadLoginUser(USER_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.UNAUTHORIZED.getHttpStatus()));
    }

    @Test
    void profileChangeTakesEffectWithoutEviction() {
        SysUserDO renamed = user(STATUS_ENABLED);
        renamed.setDisplayName("新名字");
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED), renamed);
        stubAuthorization("system:user:list");

        assertThat(securitySnapshotService.loadLoginUser(USER_ID).getDisplayName()).isEqualTo("测试员");
        assertThat(securitySnapshotService.loadLoginUser(USER_ID).getDisplayName()).isEqualTo("新名字");
        verify(roleMapper, times(1)).selectList(any());
    }

    @Test
    void evictingUserReloadsAuthorizationOnNextRequest() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED));
        stubAuthorization("system:user:list");
        assertThat(securitySnapshotService.loadLoginUser(USER_ID).getPermissions())
                .containsExactly("system:user:list");

        // 权限被收回，并主动失效：下一个请求即生效
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of());
        snapshotCache.evictUser(USER_ID);

        LoginUser next = securitySnapshotService.loadLoginUser(USER_ID);
        assertThat(next.getPermissions()).isEmpty();
        assertThat(next.getAuthorityCodes()).containsExactly("ROLE_nurse");
    }

    @Test
    void evictingRoleReloadsAuthorizationForUsersHoldingIt() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED));
        stubAuthorization("system:user:list");
        assertThat(securitySnapshotService.loadLoginUser(USER_ID).getRoleCodes()).containsExactly("nurse");

        // 角色被停用：角色查询不再返回它
        when(roleMapper.selectList(any())).thenReturn(List.of());
        snapshotCache.evictRole(ROLE_ID);

        LoginUser next = securitySnapshotService.loadLoginUser(USER_ID);
        assertThat(next.getRoleCodes()).isEmpty();
        assertThat(next.getPermissions()).isEmpty();
    }

    @Test
    void superAdminCatalogExpansionIsCached() {
        when(userMapper.selectById(USER_ID)).thenReturn(user(STATUS_ENABLED));
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole()));
        when(roleMapper.selectList(any())).thenReturn(List.of(role("super_admin")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(rolePermission("*:*:*")));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of());
        when(permissionMapper.selectList(any())).thenReturn(List.of(permission("*:*:*"), permission("system:user:list")));

        securitySnapshotService.loadLoginUser(USER_ID);
        LoginUser second = securitySnapshotService.loadLoginUser(USER_ID);

        assertThat(second.isSuperAdmin()).isTrue();
        assertThat(second.getAuthorityCodes()).contains("system:user:list");
        verify(permissionMapper, times(1)).selectList(any());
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

    @Test
    void defaultCampusComesFromStaffDeptCampus() {
        SysUserDO withStaff = user(STATUS_ENABLED);
        withStaff.setStaffId(5001L);
        when(userMapper.selectById(USER_ID)).thenReturn(withStaff);
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole()));
        when(roleMapper.selectList(any())).thenReturn(List.of(role("nurse")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(rolePermission("system:user:list")));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of(userHospital(20L), userHospital(30L)));
        StaffDeptProvider staffProvider = mock(StaffDeptProvider.class);
        DeptScopeProvider deptProvider = mock(DeptScopeProvider.class);
        when(staffDeptProvider.getIfAvailable()).thenReturn(staffProvider);
        when(deptScopeProvider.getIfAvailable()).thenReturn(deptProvider);
        when(staffProvider.findDeptIdByStaffId(5001L)).thenReturn(7001L);
        when(deptProvider.campusOfDept(7001L)).thenReturn(30L);

        LoginUser loginUser = securitySnapshotService.loadLoginUser(USER_ID);

        assertThat(loginUser.getDefaultHospitalId()).as("员工档案科室所在院区优先").isEqualTo(30L);
    }

    @Test
    void defaultCampusFallsBackWhenStaffDeptIsOutsideAuthorizedCampuses() {
        SysUserDO withStaff = user(STATUS_ENABLED);
        withStaff.setStaffId(5001L);
        when(userMapper.selectById(USER_ID)).thenReturn(withStaff);
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole()));
        when(roleMapper.selectList(any())).thenReturn(List.of(role("nurse")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(rolePermission("system:user:list")));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of(userHospital(20L)));
        StaffDeptProvider staffProvider = mock(StaffDeptProvider.class);
        DeptScopeProvider deptProvider = mock(DeptScopeProvider.class);
        when(staffDeptProvider.getIfAvailable()).thenReturn(staffProvider);
        when(deptScopeProvider.getIfAvailable()).thenReturn(deptProvider);
        when(staffProvider.findDeptIdByStaffId(5001L)).thenReturn(7001L);
        when(deptProvider.campusOfDept(7001L)).thenReturn(99L);

        LoginUser loginUser = securitySnapshotService.loadLoginUser(USER_ID);

        assertThat(loginUser.getDefaultHospitalId()).as("科室院区不在授权范围内时回落授权院区第一条").isEqualTo(20L);
    }

    /**
     * 角色与医院绑定的桩：非超级管理员路径不查询权限码目录。
     */
    private void stubAuthorization(String permissionCode) {
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole()));
        when(roleMapper.selectList(any())).thenReturn(List.of(role("nurse")));
        when(rolePermissionMapper.selectList(any())).thenReturn(List.of(rolePermission(permissionCode)));
        when(userHospitalMapper.selectList(any())).thenReturn(List.of(userHospital(30L)));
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
