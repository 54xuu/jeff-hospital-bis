package com.jeff.bis.hospital.vo;

import java.time.LocalDateTime;

/**
 * 医院返回结构。
 *
 * @param id         医院 ID（雪花 ID，JSON 中为字符串）
 * @param orgId      所属医院（顶层组织机构）ID
 * @param code       医院编码
 * @param name       医院名称
 * @param level      医院等级
 * @param nature     医院性质
 * @param address    地址
 * @param phone      联系电话
 * @param bedCount   床位数
 * @param sortOrder  排序号
 * @param status     状态：1 启用 / 0 停用
 * @param logoUrl    医院 Logo：外部地址或站内路径
 * @param remark     备注
 * @param createTime 创建时间
 */
public record HospitalVO(
        Long id,
        Long orgId,
        String code,
        String name,
        String level,
        String nature,
        String address,
        String phone,
        Integer bedCount,
        Integer sortOrder,
        Integer status,
        String logoUrl,
        String remark,
        LocalDateTime createTime) {
}
