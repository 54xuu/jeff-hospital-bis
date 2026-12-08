package com.jeff.bis.system.spi;

import java.util.List;

/**
 * 院区范围提供方：由医院模块实现，系统管理模块用于把「角色绑定医院」展开为院区集合。
 */
public interface CampusScopeProvider {

    /**
     * 某医院下全部未删除院区的 ID。
     */
    List<Long> campusIdsOfOrg(Long orgId);

    /**
     * 院区是否存在且未删除。
     */
    boolean campusExists(Long campusId);

    /**
     * 院区所属医院 ID；院区不存在返回 {@code null}。
     */
    Long orgOfCampus(Long campusId);

    /**
     * 医院是否存在且未删除。
     */
    boolean orgExists(Long orgId);
}
