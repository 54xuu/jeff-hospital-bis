package com.jeff.bis.system.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 角色新增 / 编辑入参。
 *
 * @param id          编辑时的角色 ID（{@code PUT /api/system/role} 由请求体传入）
 * @param code        角色编码（创建后不可修改）
 * @param name        角色名称
 * @param status      状态：1 启用 / 0 停用，缺省启用
 * @param remark      备注
 * @param permissions 权限码集合，取值须存在于权限码目录
 */
public record SysRoleSaveRequest(
        Long id,

        @NotBlank(message = "角色编码不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_.-]{2,64}$",
                message = "角色编码只能包含字母、数字、下划线、点与中划线，长度 2~64")
        String code,

        @NotBlank(message = "角色名称不能为空")
        @Size(max = 64, message = "角色名称长度不能超过 64")
        String name,

        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,

        @Size(max = 255, message = "备注长度不能超过 255")
        String remark,

        List<String> permissions) {
}
