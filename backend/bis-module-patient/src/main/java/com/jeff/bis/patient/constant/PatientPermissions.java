package com.jeff.bis.patient.constant;

/**
 * 患者管理模块权限码。
 *
 * <p>权限码同时用于 {@code @PreAuthorize} 校验与权限码目录（{@code SYS_PERMISSION}）种子，
 * 新增权限码时需同步在迁移脚本（{@code V5__patient.sql}）中幂等插入目录。
 */
public final class PatientPermissions {

    public static final String LIST = "patient:list";
    public static final String SAVE = "patient:save";
    public static final String DELETE = "patient:delete";

    /**
     * 查看患者完整敏感字段（证件号、手机号、地址）所需权限码。
     */
    public static final String DETAIL = "patient:detail";

    private PatientPermissions() {
    }
}
