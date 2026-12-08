package com.jeff.bis.hospital.vo;

import java.time.LocalDateTime;

/**
 * 医院（顶层组织机构）返回结构。
 *
 * @param id        医院 ID（雪花 ID，JSON 中为字符串）
 * @param code      医院编码
 * @param name      医院名称
 * @param logoUrl   医院 Logo
 * @param address   地址
 * @param phone     联系电话
 * @param sortOrder 排序号
 * @param status    状态：1 启用 / 0 停用
 * @param remark    备注
 * @param createTime 创建时间
 */
public record HospitalOrgVO(
        Long id,
        String code,
        String name,
        String logoUrl,
        String address,
        String phone,
        Integer sortOrder,
        Integer status,
        String remark,
        LocalDateTime createTime) {
}
