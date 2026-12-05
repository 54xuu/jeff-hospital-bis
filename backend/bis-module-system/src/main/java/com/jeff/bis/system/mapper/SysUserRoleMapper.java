package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysUserRoleDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户与角色关联 Mapper。
 */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRoleDO> {
}
