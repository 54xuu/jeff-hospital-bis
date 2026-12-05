package com.jeff.bis.hospital.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.hospital.entity.HospitalDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 医院 Mapper。
 */
@Mapper
public interface HospitalMapper extends BaseMapper<HospitalDO> {
}
