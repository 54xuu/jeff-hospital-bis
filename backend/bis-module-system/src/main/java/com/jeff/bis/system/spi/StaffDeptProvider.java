package com.jeff.bis.system.spi;

/**
 * 员工档案提供方：由员工模块实现，系统管理模块用于解析当前用户所属科室。
 *
 * <p>员工模块未接入时返回 {@code null}，用户快照的科室字段为空，不影响认证与权限校验。
 */
public interface StaffDeptProvider {

    /**
     * 按员工档案 ID 查询所属科室 ID；档案不存在、已删除或未分配科室时返回 {@code null}。
     */
    Long findDeptIdByStaffId(Long staffId);
}
