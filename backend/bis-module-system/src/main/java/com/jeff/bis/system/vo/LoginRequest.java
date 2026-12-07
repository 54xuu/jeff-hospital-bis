package com.jeff.bis.system.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 登录入参。
 *
 * @param username   用户名
 * @param password   明文口令（仅用于校验，禁止记录日志与审计）
 * @param hospitalId 登录页选择的院区 ID；为空时沿用用户授权医院中的默认医院
 */
public record LoginRequest(
        @NotBlank(message = "用户名不能为空")
        @Size(max = 64, message = "用户名长度不能超过 64")
        String username,

        @NotBlank(message = "口令不能为空")
        @Size(max = 64, message = "口令长度不能超过 64")
        String password,

        Long hospitalId) {

    /**
     * 不带院区的登录入参：兼容接口级用例与未改造的调用方。
     */
    public LoginRequest(String username, String password) {
        this(username, password, null);
    }
}
