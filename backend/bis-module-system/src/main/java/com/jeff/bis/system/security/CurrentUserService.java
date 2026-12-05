package com.jeff.bis.system.security;

import java.util.Optional;

/**
 * 当前登录用户访问入口。系统管理模块内部与其余业务模块均可使用。
 */
public interface CurrentUserService {

    /**
     * 当前登录用户；未登录返回空。
     */
    Optional<LoginUser> currentUser();

    /**
     * 当前登录用户；未登录抛出 401。
     */
    LoginUser requireCurrentUser();

    /**
     * 当前用户是否持有全权限码 {@code *:*:*}。
     */
    boolean isSuperAdmin();
}
