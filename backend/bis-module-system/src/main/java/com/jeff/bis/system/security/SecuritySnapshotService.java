package com.jeff.bis.system.security;

/**
 * 登录用户授权快照加载：按用户 ID 读取最新的角色、权限码与授权医院。
 */
public interface SecuritySnapshotService {

    /**
     * 加载用户授权快照。
     *
     * @param userId 用户 ID
     * @return 登录用户主体
     * @throws com.jeff.bis.framework.common.BizException 用户不存在、已逻辑删除或已停用时抛出 401
     */
    LoginUser loadLoginUser(Long userId);
}
