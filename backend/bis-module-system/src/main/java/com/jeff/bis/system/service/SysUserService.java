package com.jeff.bis.system.service;

import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.vo.SysUserPageQuery;
import com.jeff.bis.system.vo.SysUserSaveRequest;
import com.jeff.bis.system.vo.SysUserVO;

/**
 * 系统用户管理：分页、新增、编辑、删除、启用停用与重置口令。
 */
public interface SysUserService {

    /**
     * 用户分页列表。非超级管理员只能看到自己授权医院范围内的用户。
     */
    PageResult<SysUserVO> page(SysUserPageQuery query);

    /**
     * 新增用户并绑定角色与授权医院。
     */
    SysUserVO create(SysUserSaveRequest request);

    /**
     * 编辑用户（含角色与授权医院重新绑定；口令非空时重置）。
     */
    SysUserVO update(Long id, SysUserSaveRequest request);

    /**
     * 逻辑删除用户。
     */
    void delete(Long id);

    /**
     * 启用 / 停用用户。
     */
    void updateStatus(Long id, Integer status);

    /**
     * 管理员重置口令，并解除登录锁定。
     */
    void resetPassword(Long id, String password);
}
