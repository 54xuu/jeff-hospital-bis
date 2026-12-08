package com.jeff.bis.system.service;

import com.jeff.bis.system.vo.RoleOrgItem;

import java.util.List;

/**
 * 角色的数据范围（组织机构绑定）。
 *
 * <p>严格模式：未绑定任何机构的角色不贡献数据范围；保存后需立即让授权快照失效。
 */
public interface RoleOrgService {

    /**
     * 查询角色绑定的机构。
     */
    List<RoleOrgItem> listByRole(Long roleId);

    /**
     * 全量替换角色的机构绑定。
     *
     * @throws com.jeff.bis.framework.common.BizException 角色不存在、机构不存在或跨医院配置
     */
    List<RoleOrgItem> save(Long roleId, List<RoleOrgItem> orgs);
}
