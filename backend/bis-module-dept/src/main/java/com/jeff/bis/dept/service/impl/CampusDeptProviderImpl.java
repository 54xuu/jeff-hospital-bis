package com.jeff.bis.dept.service.impl;

import com.jeff.bis.dept.service.DeptService;
import com.jeff.bis.dept.vo.DeptTreeQuery;
import com.jeff.bis.dept.vo.DeptVO;
import com.jeff.bis.system.spi.CampusDeptNode;
import com.jeff.bis.system.spi.CampusDeptProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 院区科室提供方实现：给医院管理模块组装三级组织机构树。
 *
 * <p>直接复用科室服务，数据范围仍由科室模块的隔离规则决定，不额外放开权限。
 */
@Service
public class CampusDeptProviderImpl implements CampusDeptProvider {

    private final DeptService deptService;

    public CampusDeptProviderImpl(DeptService deptService) {
        this.deptService = deptService;
    }

    @Override
    public List<CampusDeptNode> findTreesByCampus(List<Long> hospitalIds) {
        if (hospitalIds == null || hospitalIds.isEmpty()) {
            return List.of();
        }
        List<CampusDeptNode> nodes = new ArrayList<>();
        for (Long hospitalId : hospitalIds) {
            DeptTreeQuery query = new DeptTreeQuery();
            query.setHospitalId(hospitalId);
            deptService.tree(query).forEach(dept -> nodes.add(toNode(dept, hospitalId)));
        }
        return nodes;
    }

    private static CampusDeptNode toNode(DeptVO dept, Long hospitalId) {
        List<CampusDeptNode> children = dept.getChildren() == null
                ? List.of()
                : dept.getChildren().stream().map(child -> toNode(child, hospitalId)).toList();
        return new CampusDeptNode(dept.getId(), hospitalId, dept.getCode(), dept.getName(), dept.getType(),
                dept.getLeader(), dept.getStatus(), dept.getSortOrder(), dept.getRemark(), children);
    }
}
