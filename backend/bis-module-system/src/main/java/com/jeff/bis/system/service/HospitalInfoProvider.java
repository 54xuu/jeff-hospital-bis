package com.jeff.bis.system.service;

import com.jeff.bis.system.vo.HospitalBrief;

import java.util.Collection;
import java.util.List;

/**
 * 医院基础信息提供方：由医院模块实现，系统管理模块用于回填用户授权医院的编码与名称。
 *
 * <p>医院表由后续版本创建；在实现方缺失时，系统管理模块只返回医院 ID，不影响认证与权限校验。
 */
public interface HospitalInfoProvider {

    /**
     * 按医院 ID 批量查询简要信息；不存在的 ID 可不出现在结果中。
     */
    List<HospitalBrief> findByIds(Collection<Long> hospitalIds);

    /**
     * 院区所属医院名称；院区不存在、未挂医院或医院模块未接入时返回 {@code null}。
     */
    String orgNameOfCampus(Long campusId);
}
