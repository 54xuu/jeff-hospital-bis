package com.jeff.bis.staff.vo;

import java.time.LocalDateTime;

/**
 * 员工返回结构。
 *
 * @param id           员工 ID（雪花 ID，JSON 中为字符串）
 * @param hospitalId   所属医院 ID
 * @param staffNo      院内工号
 * @param name         姓名
 * @param pinyinCode   姓名拼音码
 * @param gender       性别（字典 gender）
 * @param deptId       所属科室 ID
 * @param title        职称
 * @param position     职务
 * @param jobCategory  岗位类别
 * @param qualification 资质与执业证书
 * @param phone        联系电话
 * @param status       状态：1 在职 / 0 离职
 * @param remark       备注
 * @param createTime   创建时间
 */
public record StaffVO(
        Long id,
        Long hospitalId,
        String staffNo,
        String name,
        String pinyinCode,
        String gender,
        Long deptId,
        String title,
        String position,
        String jobCategory,
        String qualification,
        String phone,
        Integer status,
        String remark,
        LocalDateTime createTime) {
}
