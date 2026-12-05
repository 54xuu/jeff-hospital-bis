package com.jeff.bis.system.vo;

import java.time.LocalDateTime;

/**
 * 个人中心资料。
 *
 * @param userId             用户 ID
 * @param username           用户名
 * @param displayName        显示名
 * @param phone              联系电话
 * @param roleCodes          角色编码
 * @param lastLoginAt        最近一次登录成功时间
 * @param passwordUpdatedAt  密码最近一次修改时间
 * @param mustChangePassword 是否需要修改密码（管理员重置或密码过期）
 */
public record ProfileVO(
        Long userId,
        String username,
        String displayName,
        String phone,
        java.util.List<String> roleCodes,
        LocalDateTime lastLoginAt,
        LocalDateTime passwordUpdatedAt,
        boolean mustChangePassword) {
}
