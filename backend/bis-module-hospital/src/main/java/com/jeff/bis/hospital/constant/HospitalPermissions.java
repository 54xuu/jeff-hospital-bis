package com.jeff.bis.hospital.constant;

/**
 * 医院管理模块权限码。
 *
 * <p>权限码同时用于 {@code @PreAuthorize} 校验与权限码目录（{@code SYS_PERMISSION}）种子，
 * 新增权限码时需同步在迁移脚本（{@code V3__hospital.sql}）中幂等插入目录。
 */
public final class HospitalPermissions {

    public static final String LIST = "hospital:list";
    public static final String SAVE = "hospital:save";
    public static final String DELETE = "hospital:delete";

    private HospitalPermissions() {
    }
}
