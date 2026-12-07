package com.jeff.bis.system.vo;

import java.util.List;

/**
 * 登录用户快照：登录成功与 {@code GET /api/system/auth/me} 返回同一结构。
 *
 * @param userId             用户 ID（雪花 ID，JSON 中为字符串）
 * @param username           用户名
 * @param displayName        显示名
 * @param roleCodes          角色编码
 * @param permissions        权限码；持有全权限码 {@code *:*:*} 时只返回该码
 * @param hospitals          授权医院；超级管理员为空列表表示不限
 * @param defaultHospitalId  默认医院 ID：登录页选择的院区优先，未选择时取授权医院第一条；无授权医院时为空
 * @param defaultHospitalName 默认医院名称；医院模块未接入或医院不存在时为空
 * @param deptName           当前用户所属科室名称；未关联员工档案或未分配科室时为空
 * @param mustChangePassword 是否必须先修改密码（管理员重置或密码过期时为 true）
 */
public record UserSnapshotVO(
        Long userId,
        String username,
        String displayName,
        List<String> roleCodes,
        List<String> permissions,
        List<HospitalBrief> hospitals,
        Long defaultHospitalId,
        String defaultHospitalName,
        String deptName,
        boolean mustChangePassword) {
}
