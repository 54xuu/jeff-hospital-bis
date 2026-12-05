package com.jeff.bis.system.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.constant.SystemPermissions;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import com.jeff.bis.system.entity.SysUserHospitalDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRolePermissionMapper;
import com.jeff.bis.system.mapper.SysUserHospitalMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 授权上限守卫：非超级管理员的授权不得超出自身持有的权限与医院范围。
 *
 * <p>规则：
 * <ul>
 *   <li>可授予的角色：角色权限码全部在自身权限集合内，且不是内置超级管理员角色；</li>
 *   <li>可授予的权限码：必须在自身权限集合内，永不含 {@code *:*:*}；</li>
 *   <li>可授权的医院：必须在自身授权医院内；</li>
 *   <li>可管理的用户：其现有角色的权限码不超出自身权限集合，且授权医院不超出自身范围；</li>
 *   <li>可编辑的角色：现有权限码不超出自身权限集合，内置超级管理员角色仅超级管理员可管理。</li>
 * </ul>
 * 超级管理员不受以上限制。所有写操作在修改任何数据之前调用，违反即返回 403。
 */
@Component
public class GrantGuard {

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserHospitalMapper userHospitalMapper;
    private final CurrentUserService currentUserService;

    public GrantGuard(SysRoleMapper roleMapper,
                      SysRolePermissionMapper rolePermissionMapper,
                      SysUserRoleMapper userRoleMapper,
                      SysUserHospitalMapper userHospitalMapper,
                      CurrentUserService currentUserService) {
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userRoleMapper = userRoleMapper;
        this.userHospitalMapper = userHospitalMapper;
        this.currentUserService = currentUserService;
    }

    /**
     * 当前用户是否超级管理员。
     */
    public boolean isSuperAdmin() {
        return currentUserService.isSuperAdmin();
    }

    /**
     * 当前用户可授予的角色（超级管理员为全部未删除角色）。
     */
    public List<SysRoleDO> grantableRoles() {
        List<SysRoleDO> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRoleDO>()
                .orderByAsc(SysRoleDO::getCode));
        if (isSuperAdmin()) {
            return roles;
        }
        Set<String> own = ownPermissions();
        Map<Long, Set<String>> permissionsByRole = loadRolePermissions(roles.stream().map(SysRoleDO::getId).toList());
        return roles.stream()
                .filter(role -> !SystemPermissions.SUPER_ADMIN_ROLE.equals(role.getCode()))
                .filter(role -> own.containsAll(permissionsByRole.getOrDefault(role.getId(), Set.of())))
                .toList();
    }

    /**
     * 校验可以把给定角色授予他人。
     */
    public void assertRolesGrantable(Collection<String> roleCodes) {
        if (roleCodes == null || isSuperAdmin()) {
            return;
        }
        List<String> codes = roleCodes.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
        if (codes.isEmpty()) {
            return;
        }
        Set<String> grantable = grantableRoles().stream().map(SysRoleDO::getCode).collect(Collectors.toSet());
        List<String> beyond = codes.stream().filter(code -> !grantable.contains(code)).toList();
        if (!beyond.isEmpty()) {
            throw forbidden("只能授予权限不超过自身的角色：" + String.join("、", beyond));
        }
    }

    /**
     * 校验可以把给定权限码授予角色。
     */
    public void assertPermissionsGrantable(Collection<String> permissionCodes) {
        if (permissionCodes == null || isSuperAdmin()) {
            return;
        }
        List<String> codes = permissionCodes.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
        if (codes.isEmpty()) {
            return;
        }
        Set<String> own = ownPermissions();
        List<String> beyond = codes.stream().filter(code -> !own.contains(code)).toList();
        if (!beyond.isEmpty()) {
            throw forbidden("不能授予超出自身权限的权限码：" + String.join("、", beyond));
        }
    }

    /**
     * 校验可以把给定医院授权给他人。
     */
    public void assertHospitalsGrantable(Collection<Long> hospitalIds) {
        if (hospitalIds == null || isSuperAdmin()) {
            return;
        }
        List<Long> ids = hospitalIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return;
        }
        Set<Long> own = Set.copyOf(currentUserService.requireCurrentUser().getHospitalIds());
        List<Long> beyond = ids.stream().filter(id -> !own.contains(id)).toList();
        if (!beyond.isEmpty()) {
            throw forbidden("只能授权自己范围内的医院：" + beyond.stream().map(String::valueOf)
                    .collect(Collectors.joining("、")));
        }
    }

    /**
     * 校验可以管理（编辑、停用、删除、重置密码）给定用户。
     */
    public void assertUserManageable(Long userId) {
        if (isSuperAdmin()) {
            return;
        }
        LoginUser me = currentUserService.requireCurrentUser();
        Set<String> own = Set.copyOf(me.getPermissions());

        List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRoleDO>()
                        .eq(SysUserRoleDO::getUserId, userId))
                .stream().map(SysUserRoleDO::getRoleId).distinct().toList();
        if (!roleIds.isEmpty()) {
            Set<String> target = union(loadRolePermissions(roleIds).values());
            // 自身持有的 *:*:* 已在 isSuperAdmin 判断，此处目标含全权限码必然超出
            if (target.contains(SystemPermissions.ALL) || !own.containsAll(target)) {
                throw forbidden("无权管理权限超过自身的用户");
            }
        }

        Set<Long> ownHospitals = Set.copyOf(me.getHospitalIds());
        List<Long> targetHospitals = userHospitalMapper.selectList(new LambdaQueryWrapper<SysUserHospitalDO>()
                        .eq(SysUserHospitalDO::getUserId, userId))
                .stream().map(SysUserHospitalDO::getHospitalId).toList();
        if (!ownHospitals.containsAll(targetHospitals)) {
            throw forbidden("无权管理授权医院超出自身范围的用户");
        }
    }

    /**
     * 校验可以编辑或删除给定角色（现有权限码须在自身权限集合内）。
     */
    public void assertRoleEditable(SysRoleDO role) {
        if (isSuperAdmin()) {
            return;
        }
        if (SystemPermissions.SUPER_ADMIN_ROLE.equals(role.getCode())) {
            throw forbidden("内置超级管理员角色仅超级管理员可管理");
        }
        Set<String> own = ownPermissions();
        Set<String> current = union(loadRolePermissions(List.of(role.getId())).values());
        if (current.contains(SystemPermissions.ALL) || !own.containsAll(current)) {
            throw forbidden("无权管理权限超过自身的角色");
        }
    }

    /**
     * 当前用户生效的权限码集合（仅用于非超级管理员；调用方需先排除超级管理员）。
     */
    public Set<String> ownPermissions() {
        return Set.copyOf(currentUserService.requireCurrentUser().getPermissions());
    }

    private Map<Long, Set<String>> loadRolePermissions(List<Long> roleIds) {
        if (roleIds.isEmpty()) {
            return Map.of();
        }
        return rolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermissionDO>()
                        .in(SysRolePermissionDO::getRoleId, roleIds))
                .stream().collect(Collectors.groupingBy(SysRolePermissionDO::getRoleId,
                        Collectors.mapping(SysRolePermissionDO::getPermissionCode, Collectors.toSet())));
    }

    private static Set<String> union(Collection<Set<String>> sets) {
        return sets.stream().flatMap(Set::stream).collect(Collectors.toSet());
    }

    private static BizException forbidden(String msg) {
        return new BizException(ErrorCode.FORBIDDEN, msg);
    }
}
