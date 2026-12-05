package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.constant.SystemPermissions;
import com.jeff.bis.system.entity.SysPermissionDO;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysPermissionMapper;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRolePermissionMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.GrantGuard;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.service.SysRoleService;
import com.jeff.bis.system.vo.GrantableVO;
import com.jeff.bis.system.vo.SysRoleSaveRequest;
import com.jeff.bis.system.vo.SysRoleVO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色管理实现。角色权限码变更写入审计。
 */
@Service
public class SysRoleServiceImpl implements SysRoleService {

    private static final int STATUS_ENABLED = 1;
    private static final String PERMISSION_GRANT_ACTION = "permission:grant";

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysPermissionMapper permissionMapper;
    private final CurrentUserService currentUserService;
    private final AuditLogService auditLogService;
    private final GrantGuard grantGuard;
    private final AuthorizationSnapshotCache snapshotCache;

    public SysRoleServiceImpl(SysRoleMapper roleMapper,
                              SysRolePermissionMapper rolePermissionMapper,
                              SysUserRoleMapper userRoleMapper,
                              SysPermissionMapper permissionMapper,
                              CurrentUserService currentUserService,
                              AuditLogService auditLogService,
                              GrantGuard grantGuard,
                              AuthorizationSnapshotCache snapshotCache) {
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userRoleMapper = userRoleMapper;
        this.permissionMapper = permissionMapper;
        this.currentUserService = currentUserService;
        this.auditLogService = auditLogService;
        this.grantGuard = grantGuard;
        this.snapshotCache = snapshotCache;
    }

    @Override
    public List<SysRoleVO> list() {
        List<SysRoleDO> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRoleDO>()
                .orderByAsc(SysRoleDO::getCreateTime));
        Map<Long, List<String>> permissionsByRole = loadPermissions(roles.stream().map(SysRoleDO::getId).toList());
        return roles.stream()
                .map(role -> toVO(role, permissionsByRole.getOrDefault(role.getId(), List.of())))
                .toList();
    }

    @Override
    @BisAudit(action = "role:create", targetType = "role")
    @Transactional
    public SysRoleVO create(SysRoleSaveRequest request) {
        String code = request.code().trim();
        ensureCodeAvailable(code, null);
        grantGuard.assertPermissionsGrantable(request.permissions());
        List<String> permissions = resolvePermissions(request.permissions());
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        SysRoleDO entity = new SysRoleDO();
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        insert(entity);
        bindPermissions(entity.getId(), permissions);
        auditPermissionGrant(entity.getId(), permissions);
        return toVO(entity, permissions);
    }

    @Override
    @BisAudit(action = "role:update", targetType = "role", targetId = "#id")
    @Transactional
    public SysRoleVO update(Long id, SysRoleSaveRequest request) {
        SysRoleDO existing = requireRole(id);
        grantGuard.assertRoleEditable(existing);
        String code = request.code().trim();
        if (!existing.getCode().equals(code)) {
            throw new BizException(ErrorCode.CONFLICT, "角色编码创建后不可修改");
        }
        grantGuard.assertPermissionsGrantable(request.permissions());
        List<String> permissions = resolvePermissions(request.permissions());
        roleMapper.update(null, new LambdaUpdateWrapper<SysRoleDO>()
                .eq(SysRoleDO::getId, id)
                .set(SysRoleDO::getName, request.name().trim())
                .set(SysRoleDO::getStatus, request.status() == null ? existing.getStatus() : request.status())
                .set(SysRoleDO::getRemark, trimToNull(request.remark()))
                .set(SysRoleDO::getUpdateBy, currentUsername())
                .set(SysRoleDO::getUpdateTime, LocalDateTime.now()));
        List<String> previousPermissions = currentPermissions(id);
        bindPermissions(id, permissions);
        if (!new HashSet<>(previousPermissions).equals(new HashSet<>(permissions))) {
            auditPermissionGrant(id, permissions);
        }
        // 权限或启停变更：提交后失效持有该角色的全部用户的授权快照
        snapshotCache.evictRole(id);
        return toVO(requireRole(id), permissions);
    }

    @Override
    @BisAudit(action = "role:delete", targetType = "role", targetId = "#id")
    @Transactional
    public void delete(Long id) {
        SysRoleDO existing = requireRole(id);
        if (SystemPermissions.SUPER_ADMIN_ROLE.equals(existing.getCode())) {
            throw new BizException(ErrorCode.CONFLICT, "内置超级管理员角色不允许删除");
        }
        grantGuard.assertRoleEditable(existing);
        long boundUsers = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRoleDO>()
                .eq(SysUserRoleDO::getRoleId, id));
        if (boundUsers > 0) {
            throw new BizException(ErrorCode.CONFLICT, "角色仍被 " + boundUsers + " 个用户绑定，请先解除绑定");
        }
        roleMapper.deleteById(id);
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermissionDO>()
                .eq(SysRolePermissionDO::getRoleId, id));
        snapshotCache.evictRole(id);
    }

    @Override
    public GrantableVO grantable() {
        boolean superAdmin = grantGuard.isSuperAdmin();
        List<GrantableVO.GrantableRole> roles = grantGuard.grantableRoles().stream()
                .map(role -> new GrantableVO.GrantableRole(role.getId(), role.getCode(), role.getName()))
                .toList();
        // 非超级管理员只下发自身持有的权限码（永不含 *:*:*）
        Set<String> ownCodes = superAdmin ? Set.of() : grantGuard.ownPermissions();
        List<GrantableVO.GrantablePermission> permissions = permissionMapper.selectList(
                        new LambdaQueryWrapper<SysPermissionDO>().orderByAsc(SysPermissionDO::getSortOrder))
                .stream()
                .filter(item -> superAdmin || ownCodes.contains(item.getCode()))
                .map(item -> new GrantableVO.GrantablePermission(item.getCode(), item.getName(), item.getModule()))
                .toList();
        return new GrantableVO(superAdmin, roles, permissions);
    }

    private SysRoleDO requireRole(Long id) {
        SysRoleDO role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在");
        }
        return role;
    }

    private void ensureCodeAvailable(String code, Long excludeId) {
        LambdaQueryWrapper<SysRoleDO> wrapper = new LambdaQueryWrapper<SysRoleDO>().eq(SysRoleDO::getCode, code);
        if (excludeId != null) {
            wrapper.ne(SysRoleDO::getId, excludeId);
        }
        if (roleMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "角色编码已存在：" + code);
        }
    }

    /**
     * 唯一索引兜底：并发写入撞唯一约束时同样返回明确中文错误，而不是 500。
     * 达梦驱动把唯一冲突翻译成 {@link DataIntegrityViolationException}（{@code DuplicateKeyException} 的父类）。
     */
    private void insert(SysRoleDO entity) {
        try {
            roleMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "角色编码已存在：" + entity.getCode());
        }
    }

    /**
     * 校验权限码必须存在于权限码目录，避免写入无法识别的权限码。
     */
    private List<String> resolvePermissions(List<String> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return List.of();
        }
        List<String> codes = permissions.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .sorted()
                .toList();
        if (codes.isEmpty()) {
            return List.of();
        }
        Set<String> existing = permissionMapper.selectList(new LambdaQueryWrapper<SysPermissionDO>()
                        .in(SysPermissionDO::getCode, codes))
                .stream().map(SysPermissionDO::getCode).collect(Collectors.toSet());
        List<String> missing = codes.stream().filter(code -> !existing.contains(code)).toList();
        if (!missing.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "权限码不存在：" + String.join("、", missing));
        }
        return codes;
    }

    private void bindPermissions(Long roleId, List<String> permissions) {
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermissionDO>()
                .eq(SysRolePermissionDO::getRoleId, roleId));
        LocalDateTime now = LocalDateTime.now();
        for (String permission : permissions) {
            SysRolePermissionDO relation = new SysRolePermissionDO();
            relation.setRoleId(roleId);
            relation.setPermissionCode(permission);
            relation.setCreateTime(now);
            rolePermissionMapper.insert(relation);
        }
    }

    private List<String> currentPermissions(Long roleId) {
        return rolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermissionDO>()
                        .eq(SysRolePermissionDO::getRoleId, roleId))
                .stream().map(SysRolePermissionDO::getPermissionCode).toList();
    }

    private Map<Long, List<String>> loadPermissions(List<Long> roleIds) {
        if (roleIds.isEmpty()) {
            return Map.of();
        }
        return rolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermissionDO>()
                        .in(SysRolePermissionDO::getRoleId, roleIds))
                .stream().collect(Collectors.groupingBy(SysRolePermissionDO::getRoleId,
                        Collectors.mapping(SysRolePermissionDO::getPermissionCode, Collectors.toList())));
    }

    private void auditPermissionGrant(Long roleId, List<String> permissions) {
        auditLogService.record(currentUsername(), PERMISSION_GRANT_ACTION, "role", String.valueOf(roleId),
                AuditRecord.AuditResult.SUCCESS, "权限码=" + (permissions.isEmpty() ? "无" : String.join(",", permissions)));
    }

    private static SysRoleVO toVO(SysRoleDO entity, List<String> permissions) {
        return new SysRoleVO(entity.getId(), entity.getCode(), entity.getName(), entity.getStatus(),
                entity.getRemark(), permissions, entity.getCreateTime());
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private String currentUsername() {
        return currentUserService.requireCurrentUser().getUsername();
    }
}
