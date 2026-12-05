package com.jeff.bis.system.service;

import java.util.List;

/**
 * 医院数据范围：供医院、科室、患者等业务模块做服务端隔离。
 *
 * <p>典型用法：列表查询用 {@link #currentAuthorizedHospitalIds()} 过滤，
 * 按 ID 访问单条数据用 {@link #assertHospitalAccess(Long)} 校验。
 */
public interface UserHospitalService {

    /**
     * 当前用户是否持有全权限码 {@code *:*:*}（超级管理员）。
     */
    boolean isSuperAdmin();

    /**
     * 当前用户被授权的医院 ID 列表。
     *
     * <p>超级管理员返回空列表，表示不限制医院范围（调用方不应把空列表当作「无权限」）。
     */
    List<Long> currentAuthorizedHospitalIds();

    /**
     * 校验当前用户是否有权访问指定医院的数据，越权抛出 403。
     *
     * @param hospitalId 医院 ID
     * @throws com.jeff.bis.framework.common.BizException 无权访问时抛出（HTTP 403）
     */
    void assertHospitalAccess(Long hospitalId);
}
