package com.jeff.bis.system.service;

import com.jeff.bis.system.vo.GrantableVO;
import com.jeff.bis.system.vo.SysRoleSaveRequest;
import com.jeff.bis.system.vo.SysRoleVO;

import java.util.List;

/**
 * 角色管理：列表、新增、编辑（含权限码授权）与删除。
 */
public interface SysRoleService {

    /**
     * 全部未删除角色及其权限码。
     */
    List<SysRoleVO> list();

    /**
     * 新增角色并授权权限码。
     */
    SysRoleVO create(SysRoleSaveRequest request);

    /**
     * 编辑角色（角色编码不可修改）并重新授权权限码。
     */
    SysRoleVO update(Long id, SysRoleSaveRequest request);

    /**
     * 逻辑删除角色；内置超级管理员角色与仍被用户绑定的角色不允许删除。
     */
    void delete(Long id);

    /**
     * 当前用户可授予的角色与权限码（非超级管理员不超过自身权限）。
     */
    GrantableVO grantable();
}
