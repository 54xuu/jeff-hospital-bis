package com.jeff.bis.system.vo;

/**
 * 权限码目录项（角色配置界面使用）。
 *
 * @param id        主键
 * @param code      权限码
 * @param name      权限名称
 * @param module    所属模块
 * @param sortOrder 排序号
 * @param remark    备注
 */
public record SysPermissionVO(
        Long id,
        String code,
        String name,
        String module,
        Integer sortOrder,
        String remark) {
}
