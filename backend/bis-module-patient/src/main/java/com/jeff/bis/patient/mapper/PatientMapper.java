package com.jeff.bis.patient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.patient.entity.PatientDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 患者 Mapper。
 */
@Mapper
public interface PatientMapper extends BaseMapper<PatientDO> {
}
