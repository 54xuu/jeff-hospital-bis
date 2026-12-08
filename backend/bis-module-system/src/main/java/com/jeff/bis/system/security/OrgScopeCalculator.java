package com.jeff.bis.system.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.system.entity.SysRoleOrgDO;
import com.jeff.bis.system.mapper.SysRoleOrgMapper;
import com.jeff.bis.system.spi.CampusScopeProvider;
import com.jeff.bis.system.spi.DeptScopeProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色机构数据范围计算。
 *
 * <p>严格模式：用户所属角色都未绑定机构时，范围为空（看不到任何业务数据）；超级管理员不参与计算，
 * 由调用方直接豁免。规则：
 * <ul>
 *   <li>绑定医院 → 该医院下全部院区，不限科室；</li>
 *   <li>绑定院区 → 该院区，不限科室；</li>
 *   <li>绑定科室 → 该科室所属院区，并限定该科室及其子科室；</li>
 *   <li>多个角色取并集，再与用户授权院区取交集；只要存在医院级或院区级绑定，就不再按科室收窄。</li>
 * </ul>
 */
@Component
public class OrgScopeCalculator {

    /** 机构类型：医院 */
    static final String TYPE_ORG = "ORG";
    /** 机构类型：院区 */
    static final String TYPE_CAMPUS = "CAMPUS";
    /** 机构类型：科室 */
    static final String TYPE_DEPT = "DEPT";

    private final SysRoleOrgMapper roleOrgMapper;
    private final ObjectProvider<CampusScopeProvider> campusScopeProvider;
    private final ObjectProvider<DeptScopeProvider> deptScopeProvider;

    public OrgScopeCalculator(SysRoleOrgMapper roleOrgMapper,
                              ObjectProvider<CampusScopeProvider> campusScopeProvider,
                              ObjectProvider<DeptScopeProvider> deptScopeProvider) {
        this.roleOrgMapper = roleOrgMapper;
        this.campusScopeProvider = campusScopeProvider;
        this.deptScopeProvider = deptScopeProvider;
    }

    /**
     * 计算生效范围。
     *
     * @param roleIds             用户启用的角色 ID
     * @param authorizedCampusIds 用户授权院区（范围上限）
     */
    public OrgScope calculate(List<Long> roleIds, List<Long> authorizedCampusIds) {
        if (roleIds == null || roleIds.isEmpty() || authorizedCampusIds == null || authorizedCampusIds.isEmpty()) {
            return OrgScope.empty();
        }
        List<SysRoleOrgDO> bindings = roleOrgMapper.selectList(new LambdaQueryWrapper<SysRoleOrgDO>()
                .in(SysRoleOrgDO::getRoleId, roleIds));
        if (bindings.isEmpty()) {
            return OrgScope.empty();
        }
        CampusScopeProvider campusProvider = campusScopeProvider.getIfAvailable();
        DeptScopeProvider deptProvider = deptScopeProvider.getIfAvailable();

        Set<Long> campusIds = new LinkedHashSet<>();
        Map<Long, Set<Long>> deptsByCampus = new HashMap<>();
        boolean campusLevel = false;
        for (SysRoleOrgDO binding : bindings) {
            String type = binding.getOrgType();
            Long orgId = binding.getOrgId();
            if (orgId == null || type == null) {
                continue;
            }
            if (TYPE_ORG.equals(type)) {
                if (campusProvider == null) {
                    continue;
                }
                campusIds.addAll(campusProvider.campusIdsOfOrg(orgId));
                campusLevel = true;
            } else if (TYPE_CAMPUS.equals(type)) {
                if (campusProvider == null || !campusProvider.campusExists(orgId)) {
                    continue;
                }
                campusIds.add(orgId);
                campusLevel = true;
            } else if (TYPE_DEPT.equals(type)) {
                if (deptProvider == null) {
                    continue;
                }
                Long campusId = deptProvider.campusOfDept(orgId);
                if (campusId == null) {
                    continue;
                }
                campusIds.add(campusId);
                deptsByCampus.computeIfAbsent(campusId, key -> new LinkedHashSet<>())
                        .addAll(deptProvider.subtreeIds(orgId));
            }
        }

        // 与授权院区取交集：授权表是范围上限
        Set<Long> effectiveCampusIds = new LinkedHashSet<>(campusIds);
        effectiveCampusIds.retainAll(authorizedCampusIds);
        if (effectiveCampusIds.isEmpty()) {
            return OrgScope.empty();
        }
        if (campusLevel) {
            return new OrgScope(new ArrayList<>(effectiveCampusIds), List.of(), false);
        }
        Set<Long> effectiveDeptIds = new LinkedHashSet<>();
        effectiveCampusIds.forEach(campusId -> effectiveDeptIds.addAll(
                deptsByCampus.getOrDefault(campusId, Set.of())));
        if (effectiveDeptIds.isEmpty()) {
            return OrgScope.empty();
        }
        return new OrgScope(new ArrayList<>(effectiveCampusIds), new ArrayList<>(effectiveDeptIds), true);
    }
}
