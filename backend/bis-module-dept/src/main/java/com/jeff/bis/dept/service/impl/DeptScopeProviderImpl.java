package com.jeff.bis.dept.service.impl;

import com.jeff.bis.dept.entity.DeptDO;
import com.jeff.bis.dept.mapper.DeptScopeMapper;
import com.jeff.bis.system.spi.DeptScopeProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 科室范围提供方实现：给系统管理模块展开角色绑定的科室。
 */
@Service
public class DeptScopeProviderImpl implements DeptScopeProvider {

    private final DeptScopeMapper deptScopeMapper;

    public DeptScopeProviderImpl(DeptScopeMapper deptScopeMapper) {
        this.deptScopeMapper = deptScopeMapper;
    }

    @Override
    public Long campusOfDept(Long deptId) {
        return deptId == null ? null : deptScopeMapper.campusOfDept(deptId);
    }

    @Override
    public List<Long> subtreeIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        Map<Long, List<Long>> childrenByParent = new HashMap<>();
        for (DeptDO dept : deptScopeMapper.allDeptParents()) {
            if (dept.getParentId() != null) {
                childrenByParent.computeIfAbsent(dept.getParentId(), key -> new ArrayList<>()).add(dept.getId());
            }
        }
        List<Long> result = new ArrayList<>();
        Deque<Long> pending = new ArrayDeque<>();
        pending.push(deptId);
        while (!pending.isEmpty()) {
            Long current = pending.pop();
            if (result.contains(current)) {
                continue;
            }
            result.add(current);
            childrenByParent.getOrDefault(current, List.of()).forEach(pending::push);
        }
        return result;
    }
}
