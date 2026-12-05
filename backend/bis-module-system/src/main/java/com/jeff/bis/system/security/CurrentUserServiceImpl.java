package com.jeff.bis.system.security;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 基于安全上下文的当前用户实现。
 */
@Service
public class CurrentUserServiceImpl implements CurrentUserService {

    @Override
    public Optional<LoginUser> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof LoginUser loginUser)) {
            return Optional.empty();
        }
        return Optional.of(loginUser);
    }

    @Override
    public LoginUser requireCurrentUser() {
        return currentUser().orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED));
    }

    @Override
    public boolean isSuperAdmin() {
        return currentUser().map(LoginUser::isSuperAdmin).orElse(false);
    }
}
