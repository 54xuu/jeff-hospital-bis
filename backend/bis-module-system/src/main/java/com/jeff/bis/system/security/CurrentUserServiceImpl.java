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
 */
@Service
public class CurrentUserServiceImpl implements CurrentUserService {

    private final SysUserMapper userMapper;
    private final ObjectProvider<StaffDeptProvider> staffDeptProvider;

    public CurrentUserServiceImpl(SysUserMapper userMapper,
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
        SysUserDO row = userMapper.selectById(current.getUserId());
        if (row == null || row.getStaffId() == null) {
            return null;
        }
        StaffDeptProvider provider = staffDeptProvider.getIfAvailable();
        return provider == null ? null : provider.findDeptIdByStaffId(row.getStaffId());
    }
}
