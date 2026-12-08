package com.jeff.bis.hospital.service.impl;

import com.jeff.bis.hospital.mapper.CampusScopeMapper;
import com.jeff.bis.system.spi.CampusScopeProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 院区范围提供方实现：给系统管理模块展开角色绑定的医院。
 */
@Service
public class CampusScopeProviderImpl implements CampusScopeProvider {

    private final CampusScopeMapper campusScopeMapper;

    public CampusScopeProviderImpl(CampusScopeMapper campusScopeMapper) {
        this.campusScopeMapper = campusScopeMapper;
    }

    @Override
    public List<Long> campusIdsOfOrg(Long orgId) {
        return orgId == null ? List.of() : campusScopeMapper.campusIdsOfOrg(orgId);
    }

    @Override
    public boolean campusExists(Long campusId) {
        return campusId != null && campusScopeMapper.campusExists(campusId) > 0;
    }

    @Override
    public Long orgOfCampus(Long campusId) {
        return campusId == null ? null : campusScopeMapper.orgOfCampus(campusId);
    }

    @Override
    public boolean orgExists(Long orgId) {
        return orgId != null && campusScopeMapper.orgExists(orgId) > 0;
    }
}
