package com.jeff.bis.system.controller;

import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.store.OnlineSessionRegistry;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 在线用户：查看当前有效会话与强制下线。
 *
 * <p>会话信息来自 {@link OnlineSessionRegistry}（登录时登记、登出与失效时移除），
 * 读取时会顺带清理已过期的登记项。
 */
@RestController
@RequestMapping("/api/system/online")
public class OnlineUserController {

    private final OnlineSessionRegistry registry;

    public OnlineUserController(OnlineSessionRegistry registry) {
        this.registry = registry;
    }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('system:online:list')")
    public ApiResponse<List<OnlineUserVO>> list() {
        return ApiResponse.success(registry.listActive().stream()
                .map(session -> new OnlineUserVO(session.sessionId(), session.userId(), session.username(),
                        session.displayName(), LocalDateTime.ofInstant(session.loginTime(), ZoneId.systemDefault())))
                .toList());
    }

    /**
     * 强制下线：使该会话立即失效；用户下一次请求返回 401。
     */
    @DeleteMapping("/{sessionId}")
    @PreAuthorize("hasAuthority('system:online:list')")
    @BisAudit(action = "online:kick", targetType = "session")
    public ApiResponse<Void> kick(@PathVariable String sessionId) {
        if (!registry.expire(sessionId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "会话已失效或不存在");
        }
        return ApiResponse.success();
    }

    /**
     * 在线用户。
     */
    public record OnlineUserVO(String sessionId, Long userId, String username, String displayName,
                               LocalDateTime loginTime) {
    }
}
