package com.jeff.bis.dept.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.dept.entity.DeptDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 科室 Mapper。
 */
@Mapper
public interface DeptMapper extends BaseMapper<DeptDO> {

    /**
     * 按科室 ID 查询科室名称。
     *
     * <p>显式忽略医院数据范围：只用于解析当前登录用户自己的科室名称。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT NAME FROM DEPT WHERE ID = #{deptId} AND DELETED = 0")
    String selectNameById(@Param("deptId") Long deptId);
}
