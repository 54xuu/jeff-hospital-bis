package com.jeff.bis.system.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员重置口令入参。
 *
 * @param password 新口令（明文，仅用于生成 BCrypt 哈希，禁止记录日志与审计）
 */
public record PasswordResetRequest(
        @NotBlank(message = "口令不能为空")
        @Size(min = 8, max = 64, message = "口令长度需为 8~64")
        String password) {
}
