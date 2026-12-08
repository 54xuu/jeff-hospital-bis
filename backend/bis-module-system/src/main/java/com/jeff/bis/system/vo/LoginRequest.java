package com.jeff.bis.system.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 登录入参：院区不再由登录页选择，登录后按用户员工档案所属科室推导。
 *
 * @param username 用户名
 * @param password 明文口令（仅用于校验，禁止记录日志与审计）
 */
public record LoginRequest(
        @NotBlank(message = "用户名不能为空")
        @Size(max = 64, message = "用户名长度不能超过 64")
        String username,

        @NotBlank(message = "口令不能为空")
        @Size(max = 64, message = "口令长度不能超过 64")
        String password) {
}
