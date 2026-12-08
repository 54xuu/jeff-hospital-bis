package com.jeff.bis.system.security;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.spi.StaffDeptProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 基于安全上下文的当前用户实现。
 *
 * <p>{@code SysUserMapper} 用 {@link ObjectProvider} 延迟获取：本类位于数据范围拦截器的依赖链上
 * （拦截器 → 范围提供方 → 本类），直接注入会与 MyBatis 的 SqlSession 形成循环依赖。
 */
@Service
public class CurrentUserServiceImpl implements CurrentUserService {

    private final ObjectProvider<SysUserMapper> userMapper;
    private final ObjectProvider<StaffDeptProvider> staffDeptProvider;

    public CurrentUserServiceImpl(ObjectProvider<SysUserMapper> userMapper,
                                  ObjectProvider<StaffDeptProvider> staffDeptProvider) {
        this.userMapper = userMapper;
        this.staffDeptProvider = staffDeptProvider;
    }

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

    @Override
    public Long currentDeptId() {
        LoginUser current = currentUser().orElse(null);
        if (current == null) {
            return null;
        }
        SysUserDO row = userMapper.getObject().selectById(current.getUserId());
        if (row == null || row.getStaffId() == null) {
            return null;
        }
        StaffDeptProvider provider = staffDeptProvider.getIfAvailable();
        return provider == null ? null : provider.findDeptIdByStaffId(row.getStaffId());
    }
}
