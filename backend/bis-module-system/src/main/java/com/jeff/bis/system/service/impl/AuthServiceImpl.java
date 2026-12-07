package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.security.PasswordPolicy;
import com.jeff.bis.framework.store.OnlineSessionRegistry;
import com.jeff.bis.system.constant.SystemPermissions;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.security.ActiveHospitalSession;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.security.SecuritySnapshotService;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.service.AuthService;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.service.LoginLockService;
import com.jeff.bis.system.spi.DeptInfoProvider;
import com.jeff.bis.system.spi.StaffDeptProvider;
import com.jeff.bis.system.vo.ChangePasswordRequest;
import com.jeff.bis.system.vo.HospitalBrief;
import com.jeff.bis.system.vo.ProfileVO;
import com.jeff.bis.system.vo.LoginRequest;
import com.jeff.bis.system.vo.UpdateProfileRequest;
import com.jeff.bis.system.vo.UserSnapshotVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证实现：密码 BCrypt 校验、失败锁定、会话（Redis 或进程内存，由 {@code BIS_STORE_TYPE} 决定）与登录审计。
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final String LOGIN_ACTION = "auth:login";
    private static final String TARGET_TYPE_USER = "user";
    private static final String BAD_CREDENTIALS = "用户名或密码错误";
    private static final String ACCOUNT_DISABLED = "账号已停用";
    private static final int STATUS_ENABLED = 1;
    private static final int SECONDS_PER_MINUTE = 60;

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginLockService loginLockService;
    private final SecuritySnapshotService securitySnapshotService;
    private final CurrentUserService currentUserService;
    private final AuditLogService auditLogService;
    private final SecurityContextRepository securityContextRepository;
    private final ObjectProvider<HospitalInfoProvider> hospitalInfoProvider;
    private final ObjectProvider<StaffDeptProvider> staffDeptProvider;
    private final ObjectProvider<DeptInfoProvider> deptInfoProvider;
    private final OnlineSessionRegistry onlineSessionRegistry;
    private final PasswordManager passwordManager;
    private final PasswordPolicy passwordPolicy;

    public AuthServiceImpl(SysUserMapper userMapper,
                           PasswordEncoder passwordEncoder,
                           LoginLockService loginLockService,
                           SecuritySnapshotService securitySnapshotService,
                           CurrentUserService currentUserService,
                           AuditLogService auditLogService,
                           SecurityContextRepository securityContextRepository,
                           ObjectProvider<HospitalInfoProvider> hospitalInfoProvider,
                           ObjectProvider<StaffDeptProvider> staffDeptProvider,
                           ObjectProvider<DeptInfoProvider> deptInfoProvider,
                           OnlineSessionRegistry onlineSessionRegistry,
                           PasswordManager passwordManager,
                           PasswordPolicy passwordPolicy) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.loginLockService = loginLockService;
        this.securitySnapshotService = securitySnapshotService;
        this.currentUserService = currentUserService;
        this.auditLogService = auditLogService;
        this.securityContextRepository = securityContextRepository;
        this.hospitalInfoProvider = hospitalInfoProvider;
        this.staffDeptProvider = staffDeptProvider;
        this.deptInfoProvider = deptInfoProvider;
        this.onlineSessionRegistry = onlineSessionRegistry;
        this.passwordManager = passwordManager;
        this.passwordPolicy = passwordPolicy;
    }

    @Override
    public UserSnapshotVO login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String username = request.username().trim();
        String clientIp = clientIp(httpRequest);
        long ipLockSeconds = loginLockService.remainingLockSecondsByIp(clientIp);
        if (ipLockSeconds > 0) {
            throw loginFailed(username, null, "当前网络登录失败次数过多，请 " + minutes(ipLockSeconds) + " 分钟后再试");
        }
        long remainingLockSeconds = loginLockService.remainingLockSeconds(username);
        if (remainingLockSeconds > 0) {
            throw loginFailed(username, null, lockMessage(remainingLockSeconds));
        }
        SysUserDO user = userMapper.selectOne(new LambdaQueryWrapper<SysUserDO>()
                .eq(SysUserDO::getUsername, username));
        // 先校验密码、再报告账号状态：否则通过「账号已停用」的提示可以枚举出哪些用户名存在
        boolean passwordMatches = user != null && passwordEncoder.matches(request.password(), user.getPasswordHash());
        if (!passwordMatches) {
            loginLockService.recordFailure(username);
            loginLockService.recordFailureByIp(clientIp);
            throw loginFailed(username, user == null ? null : user.getId(),
                    resolveFailureMessage(username, BAD_CREDENTIALS));
        }
        if (!Integer.valueOf(STATUS_ENABLED).equals(user.getStatus())) {
            throw loginFailed(username, user.getId(), ACCOUNT_DISABLED);
        }
        loginLockService.clear(username);
        loginLockService.clearByIp(clientIp);
        touchLastLogin(user.getId());
        LoginUser loginUser = securitySnapshotService.loadLoginUser(user.getId());
        Long selectedHospitalId = resolveSelectedHospital(loginUser, request.hospitalId(), username, user.getId());
        if (selectedHospitalId != null) {
            loginUser = loginUser.withDefaultHospitalId(selectedHospitalId);
        }
        establishSession(loginUser, httpRequest, httpResponse);
        if (selectedHospitalId != null) {
            ActiveHospitalSession.set(httpRequest, selectedHospitalId);
        }
        auditLogService.record(username, LOGIN_ACTION, TARGET_TYPE_USER, String.valueOf(user.getId()),
                AuditRecord.AuditResult.SUCCESS, null);
        return toSnapshot(loginUser, user);
    }

    /**
     * 校验登录页选择的院区：未授权、不存在或已停用时按登录失败处理（写失败审计）。
     *
     * @return 校验通过的院区 ID；未选择时返回 {@code null}，沿用用户默认医院
     */
    private Long resolveSelectedHospital(LoginUser loginUser, Long hospitalId, String username, Long userId) {
        if (hospitalId == null) {
            return null;
        }
        if (!loginUser.isSuperAdmin() && !loginUser.getHospitalIds().contains(hospitalId)) {
            throw loginFailed(username, userId, "未授权该院区");
        }
        HospitalInfoProvider provider = hospitalInfoProvider.getIfAvailable();
        if (provider == null) {
            return hospitalId;
        }
        HospitalBrief selected = provider.findByIds(List.of(hospitalId)).stream()
                .filter(hospital -> hospitalId.equals(hospital.id()))
                .findFirst()
                .orElseThrow(() -> loginFailed(username, userId, "所选院区不存在或已删除"));
        if (selected.status() != null && selected.status() != STATUS_ENABLED) {
            throw loginFailed(username, userId, "所选院区已停用");
        }
        return hospitalId;
    }

    @Override
    public UserSnapshotVO currentSnapshot() {
        return toSnapshot(currentUserService.requireCurrentUser());
    }

    @Override
    public void logout(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            onlineSessionRegistry.remove(session.getId());
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    @Override
    public void changePassword(ChangePasswordRequest request) {
        LoginUser current = currentUserService.requireCurrentUser();
        SysUserDO user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不存在或已停用");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            auditLogService.record(current.getUsername(), "auth:password", TARGET_TYPE_USER,
                    String.valueOf(user.getId()), AuditRecord.AuditResult.FAILURE, "当前密码错误");
            throw new BizException(ErrorCode.BAD_REQUEST, "当前密码不正确");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新密码不能与当前密码相同");
        }
        passwordManager.validateNewPassword(user.getId(), user.getUsername(), request.newPassword());
        String hash = passwordEncoder.encode(request.newPassword());
        userMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysUserDO>()
                .eq(SysUserDO::getId, user.getId())
                .set(SysUserDO::getPasswordHash, hash)
                .set(SysUserDO::getPasswordUpdatedAt, LocalDateTime.now())
                .set(SysUserDO::getMustChangePassword, 0)
                .set(SysUserDO::getUpdateBy, user.getUsername())
                .set(SysUserDO::getUpdateTime, LocalDateTime.now()));
        passwordManager.record(user.getId(), hash);
        loginLockService.clear(user.getUsername());
        auditLogService.record(user.getUsername(), "auth:password", TARGET_TYPE_USER,
                String.valueOf(user.getId()), AuditRecord.AuditResult.SUCCESS, "用户自行修改密码");
    }

    @Override
    public ProfileVO profile() {
        LoginUser current = currentUserService.requireCurrentUser();
        SysUserDO user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不存在或已停用");
        }
        return toProfile(user, current);
    }

    @Override
    public ProfileVO updateProfile(UpdateProfileRequest request) {
        LoginUser current = currentUserService.requireCurrentUser();
        userMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysUserDO>()
                .eq(SysUserDO::getId, current.getUserId())
                .set(SysUserDO::getDisplayName, request.displayName().trim())
                .set(SysUserDO::getPhone, StringUtils.hasText(request.phone()) ? request.phone().trim() : null)
                .set(SysUserDO::getUpdateBy, current.getUsername())
                .set(SysUserDO::getUpdateTime, LocalDateTime.now()));
        SysUserDO user = userMapper.selectById(current.getUserId());
        return toProfile(user, current);
    }

    /**
     * 登录成功时记录最近登录时间；失败不影响登录本身。
     */
    private void touchLastLogin(Long userId) {
        try {
            userMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysUserDO>()
                    .eq(SysUserDO::getId, userId)
                    .set(SysUserDO::getLastLoginAt, LocalDateTime.now()));
        } catch (RuntimeException ex) {
            // 记录登录时间失败不应让用户登不进来
            org.slf4j.LoggerFactory.getLogger(AuthServiceImpl.class)
                    .warn("更新最近登录时间失败：userId={}", userId, ex);
        }
    }

    /**
     * 是否需要强制修改密码：管理员重置后未修改，或密码已超过有效期。
     */
    private boolean mustChangePassword(SysUserDO user) {
        return Integer.valueOf(1).equals(user.getMustChangePassword())
                || passwordPolicy.isExpired(user.getPasswordUpdatedAt());
    }

    private ProfileVO toProfile(SysUserDO user, LoginUser current) {
        return new ProfileVO(user.getId(), user.getUsername(), user.getDisplayName(), user.getPhone(),
                current.getRoleCodes(), user.getLastLoginAt(), user.getPasswordUpdatedAt(),
                mustChangePassword(user));
    }

    /**
     * 客户端 IP：优先反向代理头，其次连接地址。
     */
    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static long minutes(long seconds) {
        return (seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE;
    }

    /**
     * 建立会话并写入安全上下文；先更换会话 ID 以防会话固定攻击。
     */
    private void establishSession(LoginUser loginUser, HttpServletRequest request, HttpServletResponse response) {
        request.getSession(true);
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                loginUser, null, loginUser.getAuthorities()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        onlineSessionRegistry.register(request.getSession(false).getId(), loginUser.getUserId(),
                loginUser.getUsername(), loginUser.getDisplayName());
    }

    private String resolveFailureMessage(String username, String defaultMessage) {
        long remainingLockSeconds = loginLockService.remainingLockSeconds(username);
        return remainingLockSeconds > 0 ? lockMessage(remainingLockSeconds) : defaultMessage;
    }

    private String lockMessage(long remainingLockSeconds) {
        long minutes = (remainingLockSeconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE;
        return "账号锁定 " + minutes + " 分钟";
    }

    /**
     * 记录登录失败审计并返回业务异常：HTTP 200 + {@code code != 0} + 具体原因。
     */
    private BizException loginFailed(String username, Long userId, String reason) {
        auditLogService.record(username, LOGIN_ACTION, TARGET_TYPE_USER,
                userId == null ? null : String.valueOf(userId), AuditRecord.AuditResult.FAILURE, reason);
        return new BizException(ErrorCode.BIZ_ERROR, reason);
    }

    private UserSnapshotVO toSnapshot(LoginUser loginUser) {
        return toSnapshot(loginUser, userMapper.selectById(loginUser.getUserId()));
    }

    /**
     * @param user 用户行；为空时（极端并发下被删除）按「需要改密」处理之外不做额外判断
     */
    private UserSnapshotVO toSnapshot(LoginUser loginUser, SysUserDO user) {
        List<String> permissions = loginUser.isSuperAdmin()
                ? List.of(SystemPermissions.ALL)
                : loginUser.getPermissions();
        boolean mustChange = user != null && mustChangePassword(user);
        return new UserSnapshotVO(loginUser.getUserId(), loginUser.getUsername(), loginUser.getDisplayName(),
                loginUser.getRoleCodes(), permissions, resolveHospitals(loginUser.getHospitalIds()),
                loginUser.getDefaultHospitalId(), resolveDefaultHospitalName(loginUser.getDefaultHospitalId()),
                resolveDeptName(user), mustChange);
    }

    /**
     * 当前用户所属科室：用户关联的员工档案 → 员工所属科室 → 科室名称；任一环节缺失时返回 {@code null}。
     */
    private String resolveDeptName(SysUserDO user) {
        if (user == null || user.getStaffId() == null) {
            return null;
        }
        StaffDeptProvider staffProvider = staffDeptProvider.getIfAvailable();
        if (staffProvider == null) {
            return null;
        }
        Long deptId = staffProvider.findDeptIdByStaffId(user.getStaffId());
        if (deptId == null) {
            return null;
        }
        DeptInfoProvider deptProvider = deptInfoProvider.getIfAvailable();
        return deptProvider == null ? null : deptProvider.findNameById(deptId);
    }

    /**
     * 默认医院名称：用于首页展示当前院区；医院模块未接入或医院不存在时返回 {@code null}。
     */
    private String resolveDefaultHospitalName(Long hospitalId) {
        if (hospitalId == null) {
            return null;
        }
        HospitalInfoProvider provider = hospitalInfoProvider.getIfAvailable();
        if (provider == null) {
            return null;
        }
        return provider.findByIds(List.of(hospitalId)).stream()
                .filter(hospital -> hospitalId.equals(hospital.id()))
                .map(HospitalBrief::name)
                .findFirst()
                .orElse(null);
    }

    /**
     * 回填授权医院的编码与名称；医院模块未提供 {@link HospitalInfoProvider} 时只返回医院 ID。
     */
    private List<HospitalBrief> resolveHospitals(List<Long> hospitalIds) {
        if (hospitalIds.isEmpty()) {
            return List.of();
        }
        HospitalInfoProvider provider = hospitalInfoProvider.getIfAvailable();
        if (provider == null) {
            return hospitalIds.stream().map(id -> new HospitalBrief(id, null, null, null)).toList();
        }
        Map<Long, HospitalBrief> found = new LinkedHashMap<>();
        provider.findByIds(hospitalIds).forEach(brief -> found.put(brief.id(), brief));
        return hospitalIds.stream()
                .map(id -> found.getOrDefault(id, new HospitalBrief(id, null, null, null)))
                .toList();
    }
}
