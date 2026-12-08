package com.jeff.bis.hospital.vo;

/**
 * 登录页匿名品牌：医院名称与 Logo。
 *
 * @param orgName 医院名称；未配置医院时为 {@code null}
 * @param logoUrl 医院 Logo；未设置时为 {@code null}
 */
public record HospitalBrandingVO(String orgName, String logoUrl) {
}
