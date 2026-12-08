package com.jeff.bis.system.security;

import java.util.List;

/**
 * 生效的数据范围：院区集合 + 可选科室收窄。
 *
 * @param campusIds      可见院区（角色范围与用户授权院区的交集）
 * @param deptIds        限定科室（含子科室）
 * @param deptRestricted 是否收窄到科室：角色只绑定科室时为 true
 */
public record OrgScope(List<Long> campusIds, List<Long> deptIds, boolean deptRestricted) {

    public OrgScope {
        campusIds = List.copyOf(campusIds);
        deptIds = List.copyOf(deptIds);
    }

    /** 严格模式下的空范围：什么都看不到 */
    public static OrgScope empty() {
        return new OrgScope(List.of(), List.of(), false);
    }

    public boolean isEmpty() {
        return campusIds.isEmpty();
    }
}
