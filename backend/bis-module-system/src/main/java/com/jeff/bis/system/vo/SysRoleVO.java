package com.jeff.bis.system.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色返回结构。
 *
 * @param id          角色 ID（雪花 ID，JSON 中为字符串）
 * @param code        角色编码
 * @param name        角色名称
 * @param status      状态：1 启用 / 0 停用
 * @param remark      备注
 * @param permissions 权限码集合
 * @param createTime  创建时间
 */
public record SysRoleVO(
        Long id,
        String code,
        String name,
        Integer status,
        String remark,
        List<String> permissions,
        LocalDateTime createTime) {
}
