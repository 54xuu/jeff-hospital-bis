package com.jeff.bis.hospital.vo;

/**
 * 登录页匿名品牌信息：默认医院的名称与 Logo。
 *
 * @param hospitalName 默认医院名称；没有启用医院时为 {@code null}
 * @param logoUrl      医院 Logo 地址；未配置时为 {@code null}
 */
public record HospitalBrandingVO(String hospitalName, String logoUrl) {
}
