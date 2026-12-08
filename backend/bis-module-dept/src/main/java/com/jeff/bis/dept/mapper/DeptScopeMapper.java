package com.jeff.bis.dept.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.dept.entity.DeptDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 科室范围计算专用 Mapper：显式绕过医院数据范围。
 *
 * <p>供系统管理模块把「角色绑定科室」展开为科室子树与其所属院区。
 */
@Mapper
public interface DeptScopeMapper extends BaseMapper<DeptDO> {

    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT HOSPITAL_ID FROM DEPT WHERE ID = #{deptId} AND DELETED = 0")
    Long campusOfDept(@Param("deptId") Long deptId);

    /**
     * 全部未删除科室的 ID 与上级 ID，用于在内存中展开子树。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT ID, PARENT_ID FROM DEPT WHERE DELETED = 0")
    List<DeptDO> allDeptParents();
}
