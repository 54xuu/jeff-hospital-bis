package com.jeff.bis.system.vo;

import java.util.List;

/**
 * 当前用户可授予的角色与权限码（角色页、用户页下拉数据源）。
 *
 * <p>非超级管理员只会收到不超过自身权限的部分；内置超级管理员角色与 {@code *:*:*} 不会下发给非超级管理员。
 *
 * @param superAdmin  当前用户是否超级管理员
 * @param roles       可授予的角色
 * @param permissions 可授予的权限码
 */
public record GrantableVO(
        boolean superAdmin,
        List<GrantableRole> roles,
        List<GrantablePermission> permissions) {

    /**
     * @param id   角色 ID（雪花 ID，JSON 中为字符串）
     * @param code 角色编码
     * @param name 角色名称
     */
    public record GrantableRole(Long id, String code, String name) {
    }

    /**
     * @param code   权限码
     * @param name   权限名称
     * @param module 所属模块
     */
    public record GrantablePermission(String code, String name, String module) {
    }
}
