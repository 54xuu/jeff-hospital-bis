package com.jeff.bis.system.security;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.store.OnlineSessionRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 每个请求按用户 ID 重新加载授权快照，使权限变更、停用与逻辑删除即时生效。
 *
 * <p>会话中保存的安全上下文只用于识别用户；本过滤器把刷新后的身份写入当前请求的安全上下文
 * （不写回会话），因此 {@code @PreAuthorize} 与医院数据范围判断始终基于最新数据。
 * 用户已停用或被删除时清空上下文并使会话失效，后续由认证入口返回 401。
 */
public class RefreshLoginUserFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RefreshLoginUserFilter.class);

    private final SecuritySnapshotService securitySnapshotService;
    private final OnlineSessionRegistry onlineSessionRegistry;

    public RefreshLoginUserFilter(SecuritySnapshotService securitySnapshotService,
                                  OnlineSessionRegistry onlineSessionRegistry) {
        this.securitySnapshotService = securitySnapshotService;
        this.onlineSessionRegistry = onlineSessionRegistry;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof LoginUser sessionUser) {
            try {
                LoginUser fresh = securitySnapshotService.loadLoginUser(sessionUser.getUserId());
                LoginUser active = applyActiveHospital(request, fresh);
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(new UsernamePasswordAuthenticationToken(
                        active, null, active.getAuthorities()));
                SecurityContextHolder.setContext(context);
            } catch (BizException ex) {
                log.info("会话用户不可用，已使会话失效：userId={} reason={}", sessionUser.getUserId(), ex.getMessage());
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    onlineSessionRegistry.remove(session.getId());
                    session.invalidate();
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 会话中选定的院区优先作为默认医院；已失去授权（或医院被删除）时清除选择并回落用户默认医院。
     */
    private LoginUser applyActiveHospital(HttpServletRequest request, LoginUser fresh) {
        Long activeHospitalId = ActiveHospitalSession.get(request);
        if (activeHospitalId == null) {
            return fresh;
        }
        if (fresh.isSuperAdmin() || fresh.getHospitalIds().contains(activeHospitalId)) {
            return fresh.withDefaultHospitalId(activeHospitalId);
        }
        ActiveHospitalSession.clear(request);
        return fresh;
    }
}
