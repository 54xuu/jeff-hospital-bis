package com.jeff.bis.staff.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.staff.entity.StaffDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 员工档案 Mapper。
 */
@Mapper
public interface StaffMapper extends BaseMapper<StaffDO> {

    /**
     * 按员工档案 ID 查询所属科室 ID。
     *
     * <p>显式忽略医院数据范围：只用于解析当前登录用户自己的科室名称，
     * 用户授权医院变更后仍应能显示本人科室。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT DEPT_ID FROM STAFF WHERE ID = #{staffId} AND DELETED = 0")
    Long selectDeptIdByStaffId(@Param("staffId") Long staffId);
}
