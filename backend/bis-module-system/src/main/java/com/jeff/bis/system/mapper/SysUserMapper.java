package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysUserDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统用户 Mapper。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUserDO> {
}
