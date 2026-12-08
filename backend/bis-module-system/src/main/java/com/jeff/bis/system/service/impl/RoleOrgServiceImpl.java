package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRoleOrgDO;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRoleOrgMapper;
import com.jeff.bis.system.service.RoleOrgService;
import com.jeff.bis.system.spi.CampusScopeProvider;
import com.jeff.bis.system.spi.DeptScopeProvider;
import com.jeff.bis.system.vo.RoleOrgItem;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色数据范围实现：保存前校验机构存在且同属一家医院，保存后让授权快照失效。
 */
@Service
public class RoleOrgServiceImpl implements RoleOrgService {

    private static final String TYPE_ORG = "ORG";
    private static final String TYPE_CAMPUS = "CAMPUS";
    private static final String TYPE_DEPT = "DEPT";
    private static final String SYSTEM_OPERATOR = "system";

    private final SysRoleOrgMapper roleOrgMapper;
    private final SysRoleMapper roleMapper;
    private final ObjectProvider<CampusScopeProvider> campusScopeProvider;
    private final ObjectProvider<DeptScopeProvider> deptScopeProvider;
    private final AuthorizationSnapshotCache snapshotCache;

    public RoleOrgServiceImpl(SysRoleOrgMapper roleOrgMapper,
                              SysRoleMapper roleMapper,
                              ObjectProvider<CampusScopeProvider> campusScopeProvider,
                              ObjectProvider<DeptScopeProvider> deptScopeProvider,
                              AuthorizationSnapshotCache snapshotCache) {
        this.roleOrgMapper = roleOrgMapper;
        this.roleMapper = roleMapper;
        this.campusScopeProvider = campusScopeProvider;
        this.deptScopeProvider = deptScopeProvider;
        this.snapshotCache = snapshotCache;
    }

    @Override
    public List<RoleOrgItem> listByRole(Long roleId) {
        return roleOrgMapper.selectList(new LambdaQueryWrapper<SysRoleOrgDO>()
                        .eq(SysRoleOrgDO::getRoleId, roleId)
                        .orderByAsc(SysRoleOrgDO::getOrgType)
                        .orderByAsc(SysRoleOrgDO::getOrgId))
                .stream()
                .map(entity -> new RoleOrgItem(entity.getOrgType(), entity.getOrgId()))
                .toList();
    }

    @Override
    @Transactional
    public List<RoleOrgItem> save(Long roleId, List<RoleOrgItem> orgs) {
        SysRoleDO role = roleId == null ? null : roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在或已删除");
        }
        List<RoleOrgItem> items = orgs == null ? List.of() : orgs;
        Map<String, RoleOrgItem> unique = new LinkedHashMap<>();
        items.forEach(item -> unique.put(item.orgType() + ":" + item.orgId(), item));
        Set<Long> orgIds = new LinkedHashSet<>();
        unique.values().forEach(item -> orgIds.add(resolveOrgId(item)));
        if (orgIds.size() > 1) {
            throw new BizException(ErrorCode.CONFLICT, "角色绑定的机构必须同属一家医院");
        }

        roleOrgMapper.delete(new LambdaQueryWrapper<SysRoleOrgDO>().eq(SysRoleOrgDO::getRoleId, roleId));
        LocalDateTime now = LocalDateTime.now();
        List<RoleOrgItem> saved = new ArrayList<>();
        for (RoleOrgItem item : unique.values()) {
            SysRoleOrgDO entity = new SysRoleOrgDO();
            entity.setRoleId(roleId);
            entity.setOrgType(item.orgType());
            entity.setOrgId(item.orgId());
            entity.setCreateBy(SYSTEM_OPERATOR);
            entity.setCreateTime(now);
            roleOrgMapper.insert(entity);
            saved.add(item);
        }
        snapshotCache.evictRole(roleId);
        return saved;
    }

    /**
     * 校验机构存在并返回其所属医院 ID。
     */
    private Long resolveOrgId(RoleOrgItem item) {
        if (TYPE_ORG.equals(item.orgType())) {
            CampusScopeProvider provider = campusScopeProvider.getIfAvailable();
            if (provider != null && !provider.orgExists(item.orgId())) {
                throw new BizException(ErrorCode.NOT_FOUND, "医院不存在或已删除");
            }
            return item.orgId();
        }
        if (TYPE_CAMPUS.equals(item.orgType())) {
            CampusScopeProvider provider = campusScopeProvider.getIfAvailable();
            Long orgId = provider == null ? null : provider.orgOfCampus(item.orgId());
            if (orgId == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "院区不存在或已删除");
            }
            return orgId;
        }
        DeptScopeProvider deptProvider = deptScopeProvider.getIfAvailable();
        Long campusId = deptProvider == null ? null : deptProvider.campusOfDept(item.orgId());
        CampusScopeProvider campusProvider = campusScopeProvider.getIfAvailable();
        Long orgId = campusId == null || campusProvider == null ? null : campusProvider.orgOfCampus(campusId);
        if (orgId == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "科室不存在或已删除");
        }
        return orgId;
    }
}
