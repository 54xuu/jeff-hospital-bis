package com.jeff.bis.system.constant;

/**
 * 系统管理模块权限码与内置角色常量。
 *
 * <p>权限码同时用于 {@code @PreAuthorize} 校验与权限码目录（{@code SYS_PERMISSION}）种子，
 * 新增权限码时需同步在迁移脚本中幂等插入目录，否则超级管理员之外的授权与前端配置界面无法使用。
 */
public final class SystemPermissions {

    /**
     * 全权限码：持有者视为超级管理员，不受医院数据范围限制。
     */
    public static final String ALL = "*:*:*";

    public static final String USER_LIST = "system:user:list";
    public static final String USER_SAVE = "system:user:save";
    public static final String USER_DELETE = "system:user:delete";
    public static final String ROLE_LIST = "system:role:list";
    public static final String ROLE_SAVE = "system:role:save";
    public static final String ROLE_DELETE = "system:role:delete";
    /** 配置角色可访问的医院、院区与科室（数据范围） */
    public static final String ROLE_ORG = "system:role:org";
    public static final String AUDIT_LIST = "system:audit:list";

    /**
     * 内置超级管理员角色编码。
     */
    public static final String SUPER_ADMIN_ROLE = "super_admin";

    /**
     * 角色编码对应的权限前缀（{@code hasRole} 语义）。
     */
    public static final String ROLE_PREFIX = "ROLE_";

    private SystemPermissions() {
    }
}
