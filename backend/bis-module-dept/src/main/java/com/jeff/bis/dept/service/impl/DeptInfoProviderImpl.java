package com.jeff.bis.dept.service.impl;

import com.jeff.bis.dept.mapper.DeptMapper;
import com.jeff.bis.system.spi.DeptInfoProvider;
import org.springframework.stereotype.Service;

/**
 * 科室信息提供方实现：给系统管理模块回填当前用户所属科室名称。
 */
@Service
public class DeptInfoProviderImpl implements DeptInfoProvider {

    private final DeptMapper deptMapper;

    public DeptInfoProviderImpl(DeptMapper deptMapper) {
        this.deptMapper = deptMapper;
    }

    @Override
    public String findNameById(Long deptId) {
        if (deptId == null) {
            return null;
        }
        return deptMapper.selectNameById(deptId);
    }
}
