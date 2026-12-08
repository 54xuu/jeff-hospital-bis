package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.constant.SystemPermissions;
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
import com.jeff.bis.system.security.SecuritySnapshotService;
import com.jeff.bis.system.service.impl.AuthorizationSnapshotCache.Snapshot;
import com.jeff.bis.system.spi.DeptScopeProvider;
import com.jeff.bis.system.spi.StaffDeptProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 登录用户授权快照加载实现。
 *
 * <p>每个请求分两步：用户行实时读取（停用、删除、改名立即生效）；角色、权限码与授权医院走
 * {@link AuthorizationSnapshotCache} 本地缓存，变更时由服务主动失效。单个请求的 SQL 由 6 条降到 1 条。
 */
@Service
public class SecuritySnapshotServiceImpl implements SecuritySnapshotService {

    private static final int STATUS_ENABLED = 1;

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserHospitalMapper userHospitalMapper;
    private final SysPermissionMapper permissionMapper;
    private final AuthorizationSnapshotCache snapshotCache;
    private final OrgScopeCalculator orgScopeCalculator;
    private final ObjectProvider<StaffDeptProvider> staffDeptProvider;
    private final ObjectProvider<DeptScopeProvider> deptScopeProvider;

    public SecuritySnapshotServiceImpl(SysUserMapper userMapper,
                                       SysUserRoleMapper userRoleMapper,
                                       SysRoleMapper roleMapper,
                                       SysRolePermissionMapper rolePermissionMapper,
                                       SysUserHospitalMapper userHospitalMapper,
                                       SysPermissionMapper permissionMapper,
                                       AuthorizationSnapshotCache snapshotCache,
                                       OrgScopeCalculator orgScopeCalculator,
                                       ObjectProvider<StaffDeptProvider> staffDeptProvider,
                                       ObjectProvider<DeptScopeProvider> deptScopeProvider) {
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userHospitalMapper = userHospitalMapper;
        this.permissionMapper = permissionMapper;
        this.snapshotCache = snapshotCache;
        this.orgScopeCalculator = orgScopeCalculator;
        this.staffDeptProvider = staffDeptProvider;
        this.deptScopeProvider = deptScopeProvider;
    }

    @Override
    public LoginUser loadLoginUser(Long userId) {
        SysUserDO user = userMapper.selectById(userId);
        if (user == null || !Integer.valueOf(STATUS_ENABLED).equals(user.getStatus())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不存在或已停用");
        }
        Snapshot snapshot = snapshotCache.get(userId, this::loadAuthorization);
        return new LoginUser(userId, user.getUsername(), user.getDisplayName(), snapshot.roleCodes(),
                snapshot.permissions(), snapshot.authorityCodes(), snapshot.hospitalIds(),
                snapshot.defaultHospitalId(), snapshot.deptIds(), snapshot.deptRestricted());
    }

    /**
     * 从数据库加载授权部分并展开超级管理员的权限码目录。
     */
    private Snapshot loadAuthorization(Long userId) {
        List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRoleDO>()
                        .eq(SysUserRoleDO::getUserId, userId))
                .stream().map(SysUserRoleDO::getRoleId).distinct().toList();
        List<SysRoleDO> roles = roleIds.isEmpty() ? List.of() : roleMapper.selectList(new LambdaQueryWrapper<SysRoleDO>()
                .in(SysRoleDO::getId, roleIds)
                .eq(SysRoleDO::getStatus, STATUS_ENABLED));
        List<String> roleCodes = roles.stream().map(SysRoleDO::getCode).sorted().toList();
        List<Long> enabledRoleIds = roles.stream().map(SysRoleDO::getId).toList();
        List<String> permissions = enabledRoleIds.isEmpty() ? List.of()
                : rolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermissionDO>()
                        .in(SysRolePermissionDO::getRoleId, enabledRoleIds))
                .stream().map(SysRolePermissionDO::getPermissionCode).distinct().sorted().toList();
        List<Long> authorizedHospitalIds = userHospitalMapper.selectList(new LambdaQueryWrapper<SysUserHospitalDO>()
                        .eq(SysUserHospitalDO::getUserId, userId)
                        .orderByAsc(SysUserHospitalDO::getHospitalId))
                .stream().map(SysUserHospitalDO::getHospitalId).toList();
        // 严格模式：角色机构范围与授权院区取交集；角色未绑定机构时为空
        OrgScope orgScope = orgScopeCalculator.calculate(enabledRoleIds, authorizedHospitalIds);
        List<Long> hospitalIds = orgScope.campusIds();
        Long defaultHospitalId = resolveDefaultCampus(userId, hospitalIds);
        return new Snapshot(roleCodes, permissions, buildAuthorityCodes(roleCodes, permissions), hospitalIds,
                defaultHospitalId, orgScope.deptIds(), orgScope.deptRestricted());
    }

    /**
     * 默认院区：优先取员工档案科室所在院区，否则取授权院区第一条；无授权院区时为空。
     */
    private Long resolveDefaultCampus(Long userId, List<Long> hospitalIds) {
        if (hospitalIds.isEmpty()) {
            return null;
        }
        Long deptCampusId = campusOfUserDept(userId);
        if (deptCampusId != null && hospitalIds.contains(deptCampusId)) {
            return deptCampusId;
        }
        return hospitalIds.get(0);
    }

    /**
     * 用户员工档案所属科室的院区；任一环节缺失时返回 {@code null}。
     */
    private Long campusOfUserDept(Long userId) {
        StaffDeptProvider staffProvider = staffDeptProvider.getIfAvailable();
        DeptScopeProvider deptProvider = deptScopeProvider.getIfAvailable();
        if (staffProvider == null || deptProvider == null) {
            return null;
        }
        SysUserDO user = userMapper.selectById(userId);
        if (user == null || user.getStaffId() == null) {
            return null;
        }
        Long deptId = staffProvider.findDeptIdByStaffId(user.getStaffId());
        return deptId == null ? null : deptProvider.campusOfDept(deptId);
    }

    /**
     * 服务端校验用权限集合：权限码 + {@code ROLE_角色编码}。
     *
     * <p>持有全权限码时额外展开权限码目录，使 {@code hasAuthority('模块:资源:动作')} 对目录内全部权限码生效；
     * 因此新增权限码必须同步写入 {@code SYS_PERMISSION} 目录。
     */
    private List<String> buildAuthorityCodes(List<String> roleCodes, List<String> permissions) {
        List<String> codes = new ArrayList<>();
        roleCodes.forEach(roleCode -> codes.add(SystemPermissions.ROLE_PREFIX + roleCode));
        codes.addAll(permissions);
        if (permissions.contains(SystemPermissions.ALL)) {
            permissionMapper.selectList(new LambdaQueryWrapper<SysPermissionDO>()
                            .orderByAsc(SysPermissionDO::getSortOrder))
                    .stream().map(SysPermissionDO::getCode).forEach(codes::add);
        }
        return codes.stream().distinct().toList();
    }
}
