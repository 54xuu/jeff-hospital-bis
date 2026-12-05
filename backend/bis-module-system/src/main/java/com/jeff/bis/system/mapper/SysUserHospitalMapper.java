package com.jeff.bis.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.system.entity.SysUserHospitalDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户与授权医院关联 Mapper。
 */
@Mapper
public interface SysUserHospitalMapper extends BaseMapper<SysUserHospitalDO> {
}
