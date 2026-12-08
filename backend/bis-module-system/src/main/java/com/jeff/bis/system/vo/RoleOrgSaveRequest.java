package com.jeff.bis.system.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 保存角色的数据范围。
 *
 * @param orgs 机构列表；传空列表表示清空（严格模式下该角色不贡献任何数据）
 */
public record RoleOrgSaveRequest(
        @NotNull(message = "机构列表不能为空")
        List<@Valid RoleOrgItem> orgs) {
}
