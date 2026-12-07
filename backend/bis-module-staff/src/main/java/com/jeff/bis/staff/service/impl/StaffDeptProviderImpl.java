package com.jeff.bis.staff.service.impl;

import com.jeff.bis.staff.mapper.StaffMapper;
import com.jeff.bis.system.spi.StaffDeptProvider;
import org.springframework.stereotype.Service;

/**
 * 员工档案提供方实现：给系统管理模块解析当前用户所属科室。
 */
@Service
public class StaffDeptProviderImpl implements StaffDeptProvider {

    private final StaffMapper staffMapper;

    public StaffDeptProviderImpl(StaffMapper staffMapper) {
        this.staffMapper = staffMapper;
    }

    @Override
    public Long findDeptIdByStaffId(Long staffId) {
        if (staffId == null) {
            return null;
        }
        return staffMapper.selectDeptIdByStaffId(staffId);
    }
}
