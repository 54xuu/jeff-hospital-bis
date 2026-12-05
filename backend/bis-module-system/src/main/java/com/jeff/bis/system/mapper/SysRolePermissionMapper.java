package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色与权限码关联 Mapper。
 */
@Mapper
public interface SysRolePermissionMapper extends BaseMapper<SysRolePermissionDO> {
}
