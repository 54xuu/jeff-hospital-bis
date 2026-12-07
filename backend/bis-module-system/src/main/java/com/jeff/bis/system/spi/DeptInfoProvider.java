package com.jeff.bis.system.spi;

/**
 * 科室信息提供方：由科室模块实现，系统管理模块用于回填当前用户所属科室名称。
 *
 * <p>科室模块未接入时返回 {@code null}，用户快照的科室字段为空。
 */
public interface DeptInfoProvider {

    /**
     * 按科室 ID 查询科室名称；科室不存在或已删除时返回 {@code null}。
     */
    String findNameById(Long deptId);
}
