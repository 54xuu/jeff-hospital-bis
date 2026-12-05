package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.entity.SysUserHospitalDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysUserHospitalMapper;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.GrantGuard;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.service.LoginLockService;
import com.jeff.bis.system.service.SysUserService;
import com.jeff.bis.system.service.UserHospitalService;
import com.jeff.bis.system.vo.SysUserPageQuery;
import com.jeff.bis.system.vo.SysUserSaveRequest;
import com.jeff.bis.system.vo.SysUserVO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 系统用户管理实现。权限变更（增删改、角色与医院绑定）写入审计。
 */
@Service
public class SysUserServiceImpl implements SysUserService {

    private static final int STATUS_ENABLED = 1;
    private static final int STATUS_DISABLED = 0;
    private static final String HOSPITAL_BIND_ACTION = "hospital:bind";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserHospitalMapper userHospitalMapper;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUserService;
    private final UserHospitalService userHospitalService;
    private final AuditLogService auditLogService;
    private final LoginLockService loginLockService;
    private final GrantGuard grantGuard;
    private final AuthorizationSnapshotCache snapshotCache;
    private final PasswordManager passwordManager;

    public SysUserServiceImpl(SysUserMapper userMapper,
                              SysRoleMapper roleMapper,
                              SysUserRoleMapper userRoleMapper,
                              SysUserHospitalMapper userHospitalMapper,
                              PasswordEncoder passwordEncoder,
                              CurrentUserService currentUserService,
                              UserHospitalService userHospitalService,
                              AuditLogService auditLogService,
                              LoginLockService loginLockService,
                              GrantGuard grantGuard,
                              AuthorizationSnapshotCache snapshotCache,
                              PasswordManager passwordManager) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.userHospitalMapper = userHospitalMapper;
        this.passwordEncoder = passwordEncoder;
        this.currentUserService = currentUserService;
        this.userHospitalService = userHospitalService;
        this.auditLogService = auditLogService;
        this.loginLockService = loginLockService;
        this.grantGuard = grantGuard;
        this.snapshotCache = snapshotCache;
        this.passwordManager = passwordManager;
    }

    @Override
    public PageResult<SysUserVO> page(SysUserPageQuery query) {
        LambdaQueryWrapper<SysUserDO> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(condition -> condition
                    .like(SysUserDO::getUsername, keyword)
                    .or().like(SysUserDO::getDisplayName, keyword));
        }
        if (query.getStatus() != null) {
            wrapper.eq(SysUserDO::getStatus, query.getStatus());
        }
        List<Long> scopeHospitalIds = resolveScopeHospitalIds(query.getHospitalId());
        if (scopeHospitalIds != null) {
            if (scopeHospitalIds.isEmpty()) {
                return PageResult.of(List.of(), 0);
            }
            wrapper.inSql(SysUserDO::getId, hospitalSubQuery(scopeHospitalIds));
        }
        wrapper.orderByDesc(SysUserDO::getCreateTime);
        IPage<SysUserDO> page = userMapper.selectPage(query.toPage(), wrapper);
        List<SysUserDO> users = page.getRecords();
        List<Long> userIds = users.stream().map(SysUserDO::getId).toList();
        Map<Long, List<String>> roleCodesByUser = loadRoleCodes(userIds);
        Map<Long, List<Long>> hospitalIdsByUser = loadHospitalIds(userIds);
        List<SysUserVO> list = users.stream()
                .map(user -> toVO(user,
                        roleCodesByUser.getOrDefault(user.getId(), List.of()),
                        hospitalIdsByUser.getOrDefault(user.getId(), List.of())))
                .toList();
        return PageResult.of(list, page.getTotal());
    }

    @Override
    @BisAudit(action = "user:create", targetType = "user")
    @Transactional
    public SysUserVO create(SysUserSaveRequest request) {
        String username = request.username().trim();
        passwordManager.validateNewPassword(null, username, request.password());
        ensureUsernameAvailable(username, null);
        grantGuard.assertRolesGrantable(request.roleCodes());
        List<SysRoleDO> roles = resolveRoles(request.roleCodes());
        List<Long> hospitalIds = normalizeHospitalIds(request.hospitalIds());
        grantGuard.assertHospitalsGrantable(hospitalIds);
        assertHospitalsExist(hospitalIds);
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        SysUserDO entity = new SysUserDO();
        entity.setUsername(username);
        String passwordHash = passwordEncoder.encode(request.password());
        entity.setPasswordHash(passwordHash);
        entity.setPasswordUpdatedAt(now);
        entity.setMustChangePassword(0);
        entity.setStaffId(request.staffId());
        entity.setDisplayName(request.displayName().trim());
        entity.setPhone(trimToNull(request.phone()));
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        insert(entity);
        passwordManager.record(entity.getId(), passwordHash);
        bindRoles(entity.getId(), roles);
        bindHospitals(entity.getId(), hospitalIds);
        return toVO(entity, roleCodes(roles), hospitalIds);
    }

    @Override
    @BisAudit(action = "user:update", targetType = "user", targetId = "#id")
    @Transactional
    public SysUserVO update(Long id, SysUserSaveRequest request) {
        SysUserDO existing = requireUser(id);
        grantGuard.assertUserManageable(id);
        String username = request.username().trim();
        ensureUsernameAvailable(username, id);
        grantGuard.assertRolesGrantable(request.roleCodes());
        List<SysRoleDO> roles = resolveRoles(request.roleCodes());
        List<Long> hospitalIds = normalizeHospitalIds(request.hospitalIds());
        grantGuard.assertHospitalsGrantable(hospitalIds);
        assertHospitalsExist(hospitalIds);
        Integer nextStatus = request.status() == null ? existing.getStatus() : request.status();
        if (STATUS_DISABLED == nextStatus && id.equals(currentUserId())) {
            throw new BizException("不能停用当前登录账号");
        }
        LambdaUpdateWrapper<SysUserDO> wrapper = new LambdaUpdateWrapper<SysUserDO>()
                .eq(SysUserDO::getId, id)
                .set(SysUserDO::getUsername, username)
                .set(SysUserDO::getDisplayName, request.displayName().trim())
                .set(SysUserDO::getPhone, trimToNull(request.phone()))
                .set(SysUserDO::getStatus, nextStatus)
                .set(SysUserDO::getRemark, trimToNull(request.remark()))
                .set(SysUserDO::getStaffId, request.staffId())
                .set(SysUserDO::getUpdateBy, currentUsername())
                .set(SysUserDO::getUpdateTime, LocalDateTime.now());
        if (StringUtils.hasText(request.password())) {
            passwordManager.validateNewPassword(id, username, request.password());
            String newHash = passwordEncoder.encode(request.password());
            wrapper.set(SysUserDO::getPasswordHash, newHash)
                    .set(SysUserDO::getPasswordUpdatedAt, LocalDateTime.now());
            passwordManager.record(id, newHash);
            loginLockService.clear(username);
        }
        userMapper.update(null, wrapper);
        bindRoles(id, roles);
        List<Long> previousHospitalIds = currentHospitalIds(id);
        bindHospitals(id, hospitalIds);
        if (!new HashSet<>(previousHospitalIds).equals(new HashSet<>(hospitalIds))) {
            auditLogService.record(currentUsername(), HOSPITAL_BIND_ACTION, "user", String.valueOf(id),
                    AuditRecord.AuditResult.SUCCESS, "授权医院=" + joinIds(hospitalIds));
        }
        // 角色与授权医院都在这里变更：提交后失效该用户的授权快照，下一个请求即按新授权生效
        snapshotCache.evictUser(id);
        return toVO(requireUser(id), roleCodes(roles), hospitalIds);
    }

    @Override
    @BisAudit(action = "user:delete", targetType = "user", targetId = "#id")
    @Transactional
    public void delete(Long id) {
        requireUser(id);
        grantGuard.assertUserManageable(id);
        if (id.equals(currentUserId())) {
            throw new BizException("不能删除当前登录账号");
        }
        userMapper.deleteById(id);
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRoleDO>().eq(SysUserRoleDO::getUserId, id));
        userHospitalMapper.delete(new LambdaQueryWrapper<SysUserHospitalDO>().eq(SysUserHospitalDO::getUserId, id));
        snapshotCache.evictUser(id);
    }

    @Override
    @BisAudit(action = "user:status", targetType = "user", targetId = "#id")
    @Transactional
    public void updateStatus(Long id, Integer status) {
        requireUser(id);
        grantGuard.assertUserManageable(id);
        if (STATUS_DISABLED == status && id.equals(currentUserId())) {
            throw new BizException("不能停用当前登录账号");
        }
        userMapper.update(null, new LambdaUpdateWrapper<SysUserDO>()
                .eq(SysUserDO::getId, id)
                .set(SysUserDO::getStatus, status)
                .set(SysUserDO::getUpdateBy, currentUsername())
                .set(SysUserDO::getUpdateTime, LocalDateTime.now()));
        // 停用本身每个请求实时校验，这里失效是为了让被缓存的身份信息同步更新
        snapshotCache.evictUser(id);
    }

    @Override
    @BisAudit(action = "user:reset-password", targetType = "user", targetId = "#id")
    @Transactional
    public void resetPassword(Long id, String password) {
        SysUserDO existing = requireUser(id);
        grantGuard.assertUserManageable(id);
        passwordManager.validateNewPassword(id, existing.getUsername(), password);
        String hash = passwordEncoder.encode(password);
        userMapper.update(null, new LambdaUpdateWrapper<SysUserDO>()
                .eq(SysUserDO::getId, id)
                .set(SysUserDO::getPasswordHash, hash)
                .set(SysUserDO::getPasswordUpdatedAt, LocalDateTime.now())
                // 管理员重置后强制用户下次登录修改
                .set(SysUserDO::getMustChangePassword, 1)
                .set(SysUserDO::getUpdateBy, currentUsername())
                .set(SysUserDO::getUpdateTime, LocalDateTime.now()));
        passwordManager.record(id, hash);
        loginLockService.clear(existing.getUsername());
    }

    /**
     * 查询范围：指定医院时校验访问权；未指定时超级管理员不限，其余用户限制在授权医院内。
     *
     * @return 需要限制的医院 ID 列表；{@code null} 表示不限制
     */
    private List<Long> resolveScopeHospitalIds(Long hospitalId) {
        if (hospitalId != null) {
            userHospitalService.assertHospitalAccess(hospitalId);
            return List.of(hospitalId);
        }
        if (userHospitalService.isSuperAdmin()) {
            return null;
        }
        return userHospitalService.currentAuthorizedHospitalIds();
    }

    private String hospitalSubQuery(List<Long> hospitalIds) {
        String ids = hospitalIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        return "SELECT USER_ID FROM SYS_USER_HOSPITAL WHERE HOSPITAL_ID IN (" + ids + ")";
    }

    private SysUserDO requireUser(Long id) {
        SysUserDO user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private void ensureUsernameAvailable(String username, Long excludeId) {
        LambdaQueryWrapper<SysUserDO> wrapper = new LambdaQueryWrapper<SysUserDO>()
                .eq(SysUserDO::getUsername, username);
        if (excludeId != null) {
            wrapper.ne(SysUserDO::getId, excludeId);
        }
        if (userMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已存在：" + username);
        }
    }

    /**
     * 唯一索引兜底：并发写入撞唯一约束时同样返回明确中文错误，而不是 500。
     * 达梦驱动把唯一冲突翻译成 {@link DataIntegrityViolationException}（{@code DuplicateKeyException} 的父类）。
     */
    private void insert(SysUserDO entity) {
        try {
            userMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已存在：" + entity.getUsername());
        }
    }

    private List<SysRoleDO> resolveRoles(List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return List.of();
        }
        List<String> codes = roleCodes.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
        if (codes.isEmpty()) {
            return List.of();
        }
        List<SysRoleDO> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRoleDO>()
                .in(SysRoleDO::getCode, codes));
        Set<String> found = roles.stream().map(SysRoleDO::getCode).collect(Collectors.toSet());
        List<String> missing = codes.stream().filter(code -> !found.contains(code)).toList();
        if (!missing.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在：" + String.join("、", missing));
        }
        return roles;
    }

    private List<Long> normalizeHospitalIds(List<Long> hospitalIds) {
        if (hospitalIds == null) {
            return List.of();
        }
        return hospitalIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
    }

    /**
     * 授权医院必须存在且未删除，避免把用户绑定到无效医院后其医院范围形同虚设。
     */
    private void assertHospitalsExist(List<Long> hospitalIds) {
        hospitalIds.forEach(userHospitalService::assertHospitalAccess);
    }

    private void bindRoles(Long userId, List<SysRoleDO> roles) {
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRoleDO>().eq(SysUserRoleDO::getUserId, userId));
        LocalDateTime now = LocalDateTime.now();
        for (SysRoleDO role : roles) {
            SysUserRoleDO relation = new SysUserRoleDO();
            relation.setUserId(userId);
            relation.setRoleId(role.getId());
            relation.setCreateTime(now);
            userRoleMapper.insert(relation);
        }
    }

    private void bindHospitals(Long userId, List<Long> hospitalIds) {
        userHospitalMapper.delete(new LambdaQueryWrapper<SysUserHospitalDO>()
                .eq(SysUserHospitalDO::getUserId, userId));
        LocalDateTime now = LocalDateTime.now();
        for (Long hospitalId : hospitalIds) {
            SysUserHospitalDO relation = new SysUserHospitalDO();
            relation.setUserId(userId);
            relation.setHospitalId(hospitalId);
            relation.setCreateTime(now);
            userHospitalMapper.insert(relation);
        }
    }

    private List<Long> currentHospitalIds(Long userId) {
        return userHospitalMapper.selectList(new LambdaQueryWrapper<SysUserHospitalDO>()
                        .eq(SysUserHospitalDO::getUserId, userId)
                        .orderByAsc(SysUserHospitalDO::getHospitalId))
                .stream().map(SysUserHospitalDO::getHospitalId).toList();
    }

    private Map<Long, List<String>> loadRoleCodes(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<SysUserRoleDO> relations = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRoleDO>()
                .in(SysUserRoleDO::getUserId, userIds));
        if (relations.isEmpty()) {
            return Map.of();
        }
        List<Long> roleIds = relations.stream().map(SysUserRoleDO::getRoleId).distinct().toList();
        Map<Long, String> codeByRoleId = roleMapper.selectList(new LambdaQueryWrapper<SysRoleDO>()
                        .in(SysRoleDO::getId, roleIds))
                .stream().collect(Collectors.toMap(SysRoleDO::getId, SysRoleDO::getCode));
        return relations.stream()
                .filter(relation -> codeByRoleId.containsKey(relation.getRoleId()))
                .collect(Collectors.groupingBy(SysUserRoleDO::getUserId,
                        Collectors.mapping(relation -> codeByRoleId.get(relation.getRoleId()), Collectors.toList())));
    }

    private Map<Long, List<Long>> loadHospitalIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userHospitalMapper.selectList(new LambdaQueryWrapper<SysUserHospitalDO>()
                        .in(SysUserHospitalDO::getUserId, userIds)
                        .orderByAsc(SysUserHospitalDO::getHospitalId))
                .stream().collect(Collectors.groupingBy(SysUserHospitalDO::getUserId,
                        Collectors.mapping(SysUserHospitalDO::getHospitalId, Collectors.toList())));
    }

    private static List<String> roleCodes(List<SysRoleDO> roles) {
        return roles.stream().map(SysRoleDO::getCode).sorted().toList();
    }

    private static SysUserVO toVO(SysUserDO entity, List<String> roleCodes, List<Long> hospitalIds) {
        return new SysUserVO(entity.getId(), entity.getUsername(), entity.getDisplayName(), entity.getPhone(),
                entity.getStatus(), entity.getRemark(), roleCodes, hospitalIds, entity.getCreateTime());
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private static String joinIds(List<Long> ids) {
        return ids.isEmpty() ? "无" : ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private String currentUsername() {
        return currentUserService.requireCurrentUser().getUsername();
    }

    private Long currentUserId() {
        return currentUserService.requireCurrentUser().getUserId();
    }
}
