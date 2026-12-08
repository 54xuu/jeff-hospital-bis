package com.jeff.bis.hospital.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.hospital.entity.HospitalDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 院区范围计算专用 Mapper：显式绕过医院数据范围，只做 ID 查询。
 *
 * <p>供系统管理模块把「角色绑定医院」展开为院区集合；若受数据范围影响会自我收窄。
 */
@Mapper
public interface CampusScopeMapper extends BaseMapper<HospitalDO> {

    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT ID FROM HOSPITAL WHERE ORG_ID = #{orgId} AND DELETED = 0 ORDER BY SORT_ORDER, ID")
    List<Long> campusIdsOfOrg(@Param("orgId") Long orgId);

    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT COUNT(*) FROM HOSPITAL WHERE ID = #{campusId} AND DELETED = 0")
    long campusExists(@Param("campusId") Long campusId);

    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT ORG_ID FROM HOSPITAL WHERE ID = #{campusId} AND DELETED = 0")
    Long orgOfCampus(@Param("campusId") Long campusId);

    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT COUNT(*) FROM HOSPITAL_ORG WHERE ID = #{orgId} AND DELETED = 0")
    long orgExists(@Param("orgId") Long orgId);
}
