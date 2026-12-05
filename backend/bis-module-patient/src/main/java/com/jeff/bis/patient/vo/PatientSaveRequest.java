package com.jeff.bis.patient.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * 患者新增 / 编辑入参。
 *
 * @param hospitalId  所属医院 ID（编辑时不可变更）
 * @param patientNo   患者编号（院内唯一）
 * @param name        姓名
 * @param gender      性别：male 男 / female 女 / unknown 未知
 * @param birthday    出生日期
 * @param idType      证件类型
 * @param idNo        证件号（院内唯一）
 * @param phone       手机号
 * @param address     地址
 * @param insuranceNo 医保号
 * @param status      状态：1 启用 / 0 停用，缺省启用
 * @param remark      备注
 * @param ethnicity   民族（字典 ethnicity）
 * @param maritalStatus 婚姻状况（字典 marital_status）
 * @param occupation  职业（字典 occupation）
 * @param workUnit    工作单位
 * @param bloodType   血型（字典 blood_type）
 * @param contactName 联系人姓名
 * @param contactPhone 联系人电话
 * @param contactRelation 与患者关系
 */
public record PatientSaveRequest(

        @NotNull(message = "所属医院不能为空")
        Long hospitalId,

        @NotBlank(message = "患者编号不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,32}$",
                message = "患者编号只能包含字母、数字、下划线与中划线，长度 2~32")
        String patientNo,

        @NotBlank(message = "患者姓名不能为空")
        @Size(max = 64, message = "患者姓名长度不能超过 64")
        String name,

        @Pattern(regexp = "^(male|female|unknown)$", message = "性别只能为 male、female 或 unknown")
        String gender,

        LocalDate birthday,

        @Size(max = 32, message = "证件类型长度不能超过 32")
        String idType,

        @Size(max = 64, message = "证件号长度不能超过 64")
        String idNo,

        @Pattern(regexp = "^(1[3-9]\\d{9}|1\\d{2}\\*{4}\\d{4})?$",
                message = "手机号格式不正确，应为 11 位手机号")
        String phone,

        @Size(max = 255, message = "地址长度不能超过 255")
        String address,

        @Size(max = 64, message = "医保号长度不能超过 64")
        String insuranceNo,

        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,

        @Size(max = 255, message = "备注长度不能超过 255")
        String remark,

        @Size(max = 32, message = "民族长度不能超过 32")
        String ethnicity,

        @Size(max = 32, message = "婚姻状况长度不能超过 32")
        String maritalStatus,

        @Size(max = 32, message = "职业长度不能超过 32")
        String occupation,

        @Size(max = 255, message = "工作单位长度不能超过 255")
        String workUnit,

        @Size(max = 16, message = "血型长度不能超过 16")
        String bloodType,

        @Size(max = 64, message = "联系人姓名长度不能超过 64")
        String contactName,

        @Pattern(regexp = "^(1[3-9]\\d{9}|1\\d{2}\\*{4}\\d{4})?$",
                message = "联系人电话格式不正确，应为 11 位手机号")
        String contactPhone,

        @Size(max = 32, message = "与患者关系长度不能超过 32")
        String contactRelation) {
}
