package com.jeff.bis.system.vo;

/**
 * 医院简要信息（用户授权医院）。
 *
 * @param id     医院 ID（雪花 ID，JSON 中为字符串）
 * @param code   医院编码
 * @param name   医院名称
 * @param status 状态：1 启用 / 0 停用；未知时为 {@code null}
 */
public record HospitalBrief(Long id, String code, String name, Integer status) {
}
