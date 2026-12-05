package com.jeff.bis.system.service;

import com.jeff.bis.system.vo.SysPermissionVO;

import java.util.List;

/**
 * 权限码目录查询（角色配置界面使用）。目录由迁移脚本维护，不提供增删改。
 */
public interface SysPermissionService {

    /**
     * 全部权限码，按模块与排序号升序。
     */
    List<SysPermissionVO> list();
}
