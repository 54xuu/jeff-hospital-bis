package com.jeff.bis.system.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 用户新增 / 编辑入参。
 *
 * @param id          兼容前端表单整体提交的 ID，服务端以路径参数为准，本字段不参与处理
 * @param username    用户名
 * @param displayName 显示名
 * @param phone       联系电话
 * @param status      状态：1 启用 / 0 停用，缺省启用
 * @param remark      备注
 * @param password    明文口令：新增必填，编辑时非空则重置口令
 * @param roleCodes   角色编码集合
 * @param hospitalIds 授权医院 ID 集合
 * @param staffId     关联的员工档案 ID（可选）
 */
public record SysUserSaveRequest(
        Long id,

        @NotBlank(message = "用户名不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_.-]{3,32}$",
                message = "用户名只能包含字母、数字、下划线、点与中划线，长度 3~32")
        String username,

        @NotBlank(message = "显示名不能为空")
        @Size(max = 64, message = "显示名长度不能超过 64")
        String displayName,

        @Size(max = 32, message = "联系电话长度不能超过 32")
        String phone,

        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,

        @Size(max = 255, message = "备注长度不能超过 255")
        String remark,

        @Size(max = 64, message = "口令长度不能超过 64")
        String password,

        List<String> roleCodes,

        List<Long> hospitalIds,

        /** 关联的员工档案 ID（可选，用于从员工带出显示名） */
        Long staffId) {
}
