package com.jeff.bis.system.spi;

import java.util.List;

/**
 * 院区科室提供方：由科室模块实现，医院管理模块用于组装「医院 → 院区 → 科室」三级树。
 *
 * <p>科室模块未接入时返回空列表，组织机构树只有两级，不影响其它功能。
 */
public interface CampusDeptProvider {

    /**
     * 按院区 ID 批量取科室树（已完成层级组装，按排序号升序）。
     */
    List<CampusDeptNode> findTreesByCampus(List<Long> hospitalIds);
}
