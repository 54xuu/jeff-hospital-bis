package com.jeff.bis.patient.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 患者返回结构。
 *
 * <p>列表接口的 {@code idNo}、{@code phone}、{@code address} 为脱敏值；
 * 详情接口（需 {@code patient:detail} 权限）返回完整值。
 *
 * @param id              患者 ID（雪花 ID，JSON 中为字符串）
 * @param hospitalId      所属医院 ID
 * @param deptId          建档科室 ID（取建档人所属科室，可为空）
 * @param patientNo       患者编号
 * @param name            姓名
 * @param pinyinCode      姓名拼音码
 * @param gender          性别（字典 gender）
 * @param birthday        出生日期
 * @param age             年龄（按出生日期计算，生日为空时为空）
 * @param idType          证件类型（字典 id_type）
 * @param idNo            证件号（敏感字段）
 * @param phone           手机号（敏感字段）
 * @param address         地址（敏感字段）
 * @param insuranceNo     医保号
 * @param ethnicity       民族（字典 ethnicity）
 * @param maritalStatus   婚姻状况（字典 marital_status）
 * @param occupation      职业（字典 occupation）
 * @param workUnit        工作单位
 * @param bloodType       血型（字典 blood_type）
 * @param contactName     联系人姓名
 * @param contactPhone    联系人电话（敏感字段）
 * @param contactRelation 与患者关系
 * @param status          状态：1 启用 / 0 停用
 * @param remark          备注
 * @param createTime      创建时间
 */
public record PatientVO(
        Long id,
        Long hospitalId,
        Long deptId,
        String patientNo,
        String name,
        String pinyinCode,
        String gender,
        LocalDate birthday,
        Integer age,
        String idType,
        String idNo,
        String phone,
        String address,
        String insuranceNo,
        String ethnicity,
        String maritalStatus,
        String occupation,
        String workUnit,
        String bloodType,
        String contactName,
        String contactPhone,
        String contactRelation,
        Integer status,
        String remark,
        LocalDateTime createTime) {

    /**
     * 年龄：按出生日期与今天计算周岁；没有出生日期返回 {@code null}。
     */
    public static Integer ageOf(LocalDate birthday) {
        if (birthday == null) {
            return null;
        }
        LocalDate today = LocalDate.now();
        if (birthday.isAfter(today)) {
            return 0;
        }
        return java.time.Period.between(birthday, today).getYears();
    }
}
