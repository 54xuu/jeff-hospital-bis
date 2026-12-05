package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysUserPasswordHistoryDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 密码历史 Mapper。
 */
@Mapper
public interface SysUserPasswordHistoryMapper extends BaseMapper<SysUserPasswordHistoryDO> {
}
