package com.jeff.bis.system.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改个人资料入参（只允许改显示名与联系电话，用户名、角色、医院由管理员维护）。
 *
 * @param displayName 显示名
 * @param phone       联系电话
 */
public record UpdateProfileRequest(
        @NotBlank(message = "显示名不能为空")
        @Size(max = 64, message = "显示名长度不能超过 64")
        String displayName,
        @Size(max = 32, message = "联系电话长度不能超过 32")
        String phone) {
}
