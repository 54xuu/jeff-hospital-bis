package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysJobLogDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 定时任务日志 Mapper。
 */
@Mapper
public interface SysJobLogMapper extends BaseMapper<SysJobLogDO> {
}
