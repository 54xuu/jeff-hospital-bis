package com.jeff.bis.system.security;

import java.util.Optional;

/**
 * 当前登录用户访问入口。系统管理模块内部与其余业务模块均可使用。
 */
public interface CurrentUserService {

    /**
     * 当前登录用户；未登录返回空。
     */
    Optional<LoginUser> currentUser();

    /**
     * 当前登录用户；未登录抛出 401。
     */
    LoginUser requireCurrentUser();

    /**
     * 当前用户是否持有全权限码 {@code *:*:*}。
     */
    boolean isSuperAdmin();

    /**
     * 当前用户所属科室：用户关联的员工档案 → 员工所属科室；未登录、无档案或未分配科室时返回 {@code null}。
     *
     * <p>用于写入业务单据的科室归属，不使用授权范围里的科室集合（那是可见范围，不是本人归属）。
     */
    Long currentDeptId();
}
