package com.jeff.bis.hospital.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.hospital.entity.HospitalOrgDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 医院（顶层组织机构）Mapper。
 */
@Mapper
public interface HospitalOrgMapper extends BaseMapper<HospitalOrgDO> {
}
