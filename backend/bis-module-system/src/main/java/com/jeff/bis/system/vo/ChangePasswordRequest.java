package com.jeff.bis.system.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改密码入参。
 *
 * @param currentPassword 当前密码
 * @param newPassword     新密码（复杂度由 {@code bis.security.password.*} 策略校验）
 */
public record ChangePasswordRequest(
        @NotBlank(message = "当前密码不能为空")
        String currentPassword,
        @NotBlank(message = "新密码不能为空")
        @Size(max = 64, message = "密码长度不能超过 64 位")
        String newPassword) {
}
