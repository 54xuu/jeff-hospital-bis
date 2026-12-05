package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysAuditLogDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审计日志 Mapper（只追加与查询，不提供修改与删除）。
 */
@Mapper
public interface SysAuditLogMapper extends BaseMapper<SysAuditLogDO> {
}
