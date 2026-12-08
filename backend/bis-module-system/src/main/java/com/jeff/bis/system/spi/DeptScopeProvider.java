package com.jeff.bis.system.spi;

import java.util.List;

/**
 * 科室范围提供方：由科室模块实现，系统管理模块用于把「角色绑定科室」展开为
 * 科室子树与其所属院区。
 *
 * <p>查询忽略医院数据范围：否则用户可能因范围收窄而解析不出自己的科室。
 */
public interface DeptScopeProvider {

    /**
     * 科室所属院区；科室不存在或已删除返回 {@code null}。
     */
    Long campusOfDept(Long deptId);

    /**
     * 科室及其全部下级科室 ID。
     */
    List<Long> subtreeIds(Long deptId);
}
