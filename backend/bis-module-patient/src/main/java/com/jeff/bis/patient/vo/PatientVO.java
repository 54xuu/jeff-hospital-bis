package com.jeff.bis.patient.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 患者返回结构。
 *
 * <p>列表接口的 {@code idNo}、{@code phone}、{@code address} 为脱敏值；
 * 详情接口（需 {@code patient:detail} 权限）返回完整值。
 *
 * @param id          患者 ID（雪花 ID，JSON 中为字符串）
 * @param hospitalId  所属医院 ID
 * @param patientNo   患者编号
 * @param name        姓名
 * @param gender      性别
 * @param birthday    出生日期
 * @param idType      证件类型
 * @param idNo        证件号（敏感字段）
 * @param phone       手机号（敏感字段）
 * @param address     地址（敏感字段）
 * @param insuranceNo 医保号
 * @param status      状态：1 启用 / 0 停用
 * @param remark      备注
 * @param createTime  创建时间
 */
public record PatientVO(
        Long id,
        Long hospitalId,
        String patientNo,
        String name,
        String gender,
        LocalDate birthday,
        String idType,
        String idNo,
        String phone,
        String address,
        String insuranceNo,
        Integer status,
        String remark,
        LocalDateTime createTime) {
}
