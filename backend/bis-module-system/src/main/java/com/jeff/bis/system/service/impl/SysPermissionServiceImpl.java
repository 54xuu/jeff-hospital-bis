package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.system.entity.SysPermissionDO;
import com.jeff.bis.system.mapper.SysPermissionMapper;
import com.jeff.bis.system.service.SysPermissionService;
import com.jeff.bis.system.vo.SysPermissionVO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 权限码目录查询实现。
 */
@Service
public class SysPermissionServiceImpl implements SysPermissionService {

    private final SysPermissionMapper permissionMapper;

    public SysPermissionServiceImpl(SysPermissionMapper permissionMapper) {
        this.permissionMapper = permissionMapper;
    }

    @Override
    public List<SysPermissionVO> list() {
        return permissionMapper.selectList(new LambdaQueryWrapper<SysPermissionDO>()
                        .orderByAsc(SysPermissionDO::getModule)
                        .orderByAsc(SysPermissionDO::getSortOrder)
                        .orderByAsc(SysPermissionDO::getCode))
                .stream()
                .map(entity -> new SysPermissionVO(entity.getId(), entity.getCode(), entity.getName(),
                        entity.getModule(), entity.getSortOrder(), entity.getRemark()))
                .toList();
    }
}
