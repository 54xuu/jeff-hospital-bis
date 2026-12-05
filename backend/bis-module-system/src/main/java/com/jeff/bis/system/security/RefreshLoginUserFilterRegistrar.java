package com.jeff.bis.system.security;

import com.jeff.bis.framework.security.BisSecurityFilterRegistrar;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.stereotype.Component;

/**
 * 把 {@link RefreshLoginUserFilter} 注册到框架安全过滤链（紧随安全上下文加载之后）。
 */
@Component
public class RefreshLoginUserFilterRegistrar implements BisSecurityFilterRegistrar {

    private final SecuritySnapshotService securitySnapshotService;

    public RefreshLoginUserFilterRegistrar(SecuritySnapshotService securitySnapshotService) {
        this.securitySnapshotService = securitySnapshotService;
    }

    @Override
    public void register(HttpSecurity http) {
        http.addFilterAfter(new RefreshLoginUserFilter(securitySnapshotService), SecurityContextHolderFilter.class);
    }
}
