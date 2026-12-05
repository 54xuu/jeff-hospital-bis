package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.store.OnlineSessionRegistry;
import com.jeff.bis.system.constant.SystemPermissions;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.security.SecuritySnapshotService;
import com.jeff.bis.system.service.AuditLogService;
import com.jeff.bis.system.service.AuthService;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.service.LoginLockService;
import com.jeff.bis.system.vo.HospitalBrief;
import com.jeff.bis.system.vo.LoginRequest;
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
    private final OnlineSessionRegistry onlineSessionRegistry;

    public AuthServiceImpl(SysUserMapper userMapper,
                           PasswordEncoder passwordEncoder,
                           LoginLockService loginLockService,
                           SecuritySnapshotService securitySnapshotService,
                           CurrentUserService currentUserService,
                           AuditLogService auditLogService,
                           SecurityContextRepository securityContextRepository,
                           ObjectProvider<HospitalInfoProvider> hospitalInfoProvider,
                           OnlineSessionRegistry onlineSessionRegistry) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.loginLockService = loginLockService;
        this.securitySnapshotService = securitySnapshotService;
        this.currentUserService = currentUserService;
        this.auditLogService = auditLogService;
        this.securityContextRepository = securityContextRepository;
        this.hospitalInfoProvider = hospitalInfoProvider;
        this.onlineSessionRegistry = onlineSessionRegistry;
    }

    @Override
    public UserSnapshotVO login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String username = request.username().trim();
        long remainingLockSeconds = loginLockService.remainingLockSeconds(username);
        if (remainingLockSeconds > 0) {
            throw loginFailed(username, null, lockMessage(remainingLockSeconds));
        }
        SysUserDO user = userMapper.selectOne(new LambdaQueryWrapper<SysUserDO>()
                .eq(SysUserDO::getUsername, username));
        if (user == null) {
            loginLockService.recordFailure(username);
            throw loginFailed(username, null, resolveFailureMessage(username, BAD_CREDENTIALS));
        }
        if (!Integer.valueOf(STATUS_ENABLED).equals(user.getStatus())) {
            throw loginFailed(username, user.getId(), ACCOUNT_DISABLED);
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginLockService.recordFailure(username);
            throw loginFailed(username, user.getId(), resolveFailureMessage(username, BAD_CREDENTIALS));
        }
        loginLockService.clear(username);
        LoginUser loginUser = securitySnapshotService.loadLoginUser(user.getId());
        establishSession(loginUser, httpRequest, httpResponse);
        auditLogService.record(username, LOGIN_ACTION, TARGET_TYPE_USER, String.valueOf(user.getId()),
                AuditRecord.AuditResult.SUCCESS, null);
        return toSnapshot(loginUser);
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
        List<String> permissions = loginUser.isSuperAdmin()
                ? List.of(SystemPermissions.ALL)
                : loginUser.getPermissions();
        return new UserSnapshotVO(loginUser.getUserId(), loginUser.getUsername(), loginUser.getDisplayName(),
                loginUser.getRoleCodes(), permissions, resolveHospitals(loginUser.getHospitalIds()),
                loginUser.getDefaultHospitalId());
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
