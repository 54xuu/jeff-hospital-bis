package com.jeff.bis.system.service;

import java.util.List;

/**
 * 医院数据范围：供医院、科室、患者等业务模块做服务端隔离。
 *
 * <p>典型用法：列表查询用 {@link #currentAuthorizedHospitalIds()} 过滤，
 * 按 ID 读取用 {@link #assertHospitalAccess(Long)} 校验，写入用 {@link #requireActiveHospital(Long)} 校验。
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
     * 校验当前用户是否有权访问指定医院的数据，并确认医院存在且未删除。
     *
     * @param hospitalId 医院 ID
     * @throws com.jeff.bis.framework.common.BizException 无权访问时抛出（HTTP 403），医院不存在或已删除时抛出（HTTP 404）
     */
    void assertHospitalAccess(Long hospitalId);

    /**
     * 写入类操作使用：在 {@link #assertHospitalAccess(Long)} 的基础上要求医院处于启用状态。
     *
     * @param hospitalId 医院 ID
     * @throws com.jeff.bis.framework.common.BizException 同 {@link #assertHospitalAccess(Long)}；医院已停用时抛出（HTTP 409）
     */
    void requireActiveHospital(Long hospitalId);
}
