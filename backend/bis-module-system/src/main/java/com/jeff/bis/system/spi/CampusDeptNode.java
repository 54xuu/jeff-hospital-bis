package com.jeff.bis.system.spi;

import java.util.List;

/**
 * 三级树里的科室节点（跨模块使用的轻量结构）。
 *
 * @param id        科室 ID
 * @param campusId  所属院区 ID
 * @param code      科室编码
 * @param name      科室名称
 * @param deptType  科室类型
 * @param leader    负责人
 * @param status    状态：1 启用 / 0 停用
 * @param sortOrder 排序号
 * @param remark    备注
 * @param children  下级科室
 */
public record CampusDeptNode(
        Long id,
        Long campusId,
        String code,
        String name,
        String deptType,
        String leader,
        Integer status,
        Integer sortOrder,
        String remark,
        List<CampusDeptNode> children) {
}
