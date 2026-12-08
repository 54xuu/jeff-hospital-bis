package com.jeff.bis.system.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 角色绑定的单个机构。
 *
 * @param orgType 机构类型：ORG 医院 / CAMPUS 院区 / DEPT 科室
 * @param orgId   机构 ID
 */
public record RoleOrgItem(
        @NotBlank(message = "机构类型不能为空")
        @Pattern(regexp = "^(ORG|CAMPUS|DEPT)$", message = "机构类型只能是 ORG、CAMPUS 或 DEPT")
        String orgType,

        @NotNull(message = "机构 ID 不能为空")
        Long orgId) {
}
