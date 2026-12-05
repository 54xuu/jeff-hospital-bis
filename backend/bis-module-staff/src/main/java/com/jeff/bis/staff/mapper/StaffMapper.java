package com.jeff.bis.staff.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.staff.entity.StaffDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 员工档案 Mapper。
 */
@Mapper
public interface StaffMapper extends BaseMapper<StaffDO> {
}
