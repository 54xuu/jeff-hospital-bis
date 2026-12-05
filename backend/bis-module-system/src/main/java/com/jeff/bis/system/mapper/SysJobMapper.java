package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysJobDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 定时任务 Mapper。
 */
@Mapper
public interface SysJobMapper extends BaseMapper<SysJobDO> {
}
