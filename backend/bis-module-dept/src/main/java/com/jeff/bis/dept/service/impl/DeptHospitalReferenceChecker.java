package com.jeff.bis.dept.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.dept.entity.DeptDO;
import com.jeff.bis.dept.mapper.DeptMapper;
import com.jeff.bis.system.spi.HospitalReferenceChecker;
import org.springframework.stereotype.Component;

/**
 * 科室对医院的引用检查：医院下仍有科室时不允许删除医院。
 */
@Component
public class DeptHospitalReferenceChecker implements HospitalReferenceChecker {

    private final DeptMapper deptMapper;

    public DeptHospitalReferenceChecker(DeptMapper deptMapper) {
        this.deptMapper = deptMapper;
    }

    @Override
    public long countReferences(Long hospitalId) {
        Long count = deptMapper.selectCount(new LambdaQueryWrapper<DeptDO>()
                .eq(DeptDO::getHospitalId, hospitalId));
        return count == null ? 0 : count;
    }

    @Override
    public String referenceName() {
        return "科室";
    }
}
