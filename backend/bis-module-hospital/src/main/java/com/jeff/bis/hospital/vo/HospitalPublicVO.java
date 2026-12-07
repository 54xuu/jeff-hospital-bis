package com.jeff.bis.hospital.vo;

/**
 * 登录页匿名院区选项。
 *
 * @param id      院区 ID（雪花 ID，JSON 中为字符串）
 * @param name    院区名称
 * @param logoUrl 医院 Logo：外部地址或站内路径；未设置时为 {@code null}
 */
public record HospitalPublicVO(Long id, String name, String logoUrl) {
}
