package com.jeff.bis.dept.constant;

/**
 * 科室管理模块权限码。
 *
 * <p>权限码同时用于 {@code @PreAuthorize} 校验与权限码目录（{@code SYS_PERMISSION}）种子，
 * 新增权限码时需同步在迁移脚本（{@code V4__dept.sql}）中幂等插入目录。
 */
public final class DeptPermissions {

    public static final String LIST = "dept:list";
    public static final String SAVE = "dept:save";
    public static final String DELETE = "dept:delete";

    private DeptPermissions() {
    }
}
