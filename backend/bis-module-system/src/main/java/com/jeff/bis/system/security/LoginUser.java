package com.jeff.bis.system.security;

import com.jeff.bis.system.constant.SystemPermissions;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/**
 * 登录用户主体：存于会话安全上下文（Spring Session 落 Redis，需可序列化）。
 *
 * <p>会话中只保存身份与授权快照，不保存口令哈希；每个请求由
 * {@link RefreshLoginUserFilter} 按用户 ID 重新加载，保证权限变更、停用与逻辑删除即时生效。
 */
public final class LoginUser implements UserDetails, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String username;
    private final String displayName;
    private final List<String> roleCodes;
    private final List<String> permissions;
    private final List<String> authorityCodes;
    private final List<Long> hospitalIds;
    private final Long defaultHospitalId;
    private final List<Long> deptIds;
    private final boolean deptRestricted;

    public LoginUser(Long userId,
                     String username,
                     String displayName,
                     List<String> roleCodes,
                     List<String> permissions,
                     List<String> authorityCodes,
                     List<Long> hospitalIds,
                     Long defaultHospitalId) {
        this(userId, username, displayName, roleCodes, permissions, authorityCodes, hospitalIds, defaultHospitalId,
                List.of(), false);
    }

    public LoginUser(Long userId,
                     String username,
                     String displayName,
                     List<String> roleCodes,
                     List<String> permissions,
                     List<String> authorityCodes,
                     List<Long> hospitalIds,
                     Long defaultHospitalId,
                     List<Long> deptIds,
                     boolean deptRestricted) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.roleCodes = List.copyOf(roleCodes);
        this.permissions = List.copyOf(permissions);
        this.authorityCodes = List.copyOf(authorityCodes);
        this.hospitalIds = List.copyOf(hospitalIds);
        this.defaultHospitalId = defaultHospitalId;
        this.deptIds = List.copyOf(deptIds);
        this.deptRestricted = deptRestricted;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorityCodes.stream().map(SimpleGrantedAuthority::new).toList();
    }

    /**
     * 会话中不保存口令哈希，返回 {@code null}。
     */
    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return username;
    }

    public Long getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<String> getRoleCodes() {
        return roleCodes;
    }

    /**
     * 角色授予的原始权限码（可能包含 {@code *:*:*}）。
     */
    public List<String> getPermissions() {
        return permissions;
    }

    /**
     * 服务端校验用的权限集合：权限码 + {@code ROLE_角色编码}；超级管理员额外展开权限码目录。
     */
    public List<String> getAuthorityCodes() {
        return authorityCodes;
    }

    public List<Long> getHospitalIds() {
        return hospitalIds;
    }

    public Long getDefaultHospitalId() {
        return defaultHospitalId;
    }

    /**
     * 生效的科室范围（含子科室）；{@link #isDeptRestricted()} 为 false 时不参与过滤。
     */
    public List<Long> getDeptIds() {
        return deptIds;
    }

    /**
     * 是否把范围收窄到科室：角色只绑定了科室时为 true。
     */
    public boolean isDeptRestricted() {
        return deptRestricted;
    }

    /**
     * 以指定院区作为默认医院的新实例：登录页选择院区后、以及每个请求按会话院区覆盖时使用。
     */
    public LoginUser withDefaultHospitalId(Long hospitalId) {
        return new LoginUser(userId, username, displayName, roleCodes, permissions, authorityCodes, hospitalIds,
                hospitalId, deptIds, deptRestricted);
    }

    public boolean isSuperAdmin() {
        return permissions.contains(SystemPermissions.ALL);
    }
}
