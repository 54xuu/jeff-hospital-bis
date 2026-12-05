package com.jeff.bis.staff.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 员工新增 / 编辑入参。
 *
 * @param id            兼容前端表单整体提交的 ID，服务端以路径参数为准
 * @param hospitalId    所属医院 ID（编辑时不可变更）
 * @param staffNo       院内工号
 * @param name          姓名
 * @param gender        性别（字典 gender）
 * @param deptId        所属科室 ID
 * @param title         职称
 * @param position      职务
 * @param jobCategory   岗位类别
 * @param qualification 资质与执业证书
 * @param phone         联系电话
 * @param status        状态：1 在职 / 0 离职
 * @param remark        备注
 */
public record StaffSaveRequest(
        Long id,
        @NotNull(message = "所属医院不能为空")
        Long hospitalId,
        @NotBlank(message = "工号不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,32}$", message = "工号只能包含字母、数字、下划线与中划线，长度 2~32")
        String staffNo,
        @NotBlank(message = "姓名不能为空")
        @Size(max = 64, message = "姓名长度不能超过 64")
        String name,
        @Pattern(regexp = "^(male|female|unknown)?$", message = "性别只能为 male、female 或 unknown")
        String gender,
        Long deptId,
        @Size(max = 64, message = "职称长度不能超过 64")
        String title,
        @Size(max = 64, message = "职务长度不能超过 64")
        String position,
        @Size(max = 32, message = "岗位类别长度不能超过 32")
        String jobCategory,
        @Size(max = 255, message = "资质说明长度不能超过 255")
        String qualification,
        @Size(max = 32, message = "联系电话长度不能超过 32")
        String phone,
        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,
        @Size(max = 255, message = "备注长度不能超过 255")
        String remark) {
}
