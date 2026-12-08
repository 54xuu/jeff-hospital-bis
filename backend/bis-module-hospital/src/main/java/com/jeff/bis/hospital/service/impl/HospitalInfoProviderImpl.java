package com.jeff.bis.hospital.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.hospital.entity.HospitalDO;
import com.jeff.bis.hospital.entity.HospitalOrgDO;
import com.jeff.bis.hospital.mapper.HospitalMapper;
import com.jeff.bis.hospital.mapper.HospitalOrgMapper;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.vo.HospitalBrief;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * 医院简要信息提供方实现：供系统管理模块回填用户授权医院的编码与名称。
 *
 * <p>只按 ID 做主数据查询，不做医院数据范围过滤（调用方传入的即为该用户自己的授权医院）。
 */
@Service
public class HospitalInfoProviderImpl implements HospitalInfoProvider {

    private final HospitalMapper hospitalMapper;
    private final HospitalOrgMapper hospitalOrgMapper;

    public HospitalInfoProviderImpl(HospitalMapper hospitalMapper, HospitalOrgMapper hospitalOrgMapper) {
        this.hospitalMapper = hospitalMapper;
        this.hospitalOrgMapper = hospitalOrgMapper;
    }

    @Override
    public List<HospitalBrief> findByIds(Collection<Long> hospitalIds) {
        if (hospitalIds == null || hospitalIds.isEmpty()) {
            return List.of();
        }
        List<Long> ids = hospitalIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return hospitalMapper.selectList(new LambdaQueryWrapper<HospitalDO>()
                        .in(HospitalDO::getId, ids))
                .stream()
                .map(hospital -> new HospitalBrief(hospital.getId(), hospital.getCode(), hospital.getName(),
                        hospital.getStatus()))
                .toList();
    }

    @Override
    public String orgNameOfCampus(Long campusId) {
        if (campusId == null) {
            return null;
        }
        HospitalDO campus = hospitalMapper.selectById(campusId);
        if (campus == null || campus.getOrgId() == null) {
            return null;
        }
        HospitalOrgDO org = hospitalOrgMapper.selectById(campus.getOrgId());
        return org == null ? null : org.getName();
    }
}
