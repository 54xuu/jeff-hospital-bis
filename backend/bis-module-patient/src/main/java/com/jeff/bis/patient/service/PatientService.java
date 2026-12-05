package com.jeff.bis.patient.service;

import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.patient.vo.PatientPageQuery;
import com.jeff.bis.patient.vo.PatientSaveRequest;
import com.jeff.bis.patient.vo.PatientVO;

/**
 * 患者主数据管理。患者挂在医院下，所有读写均按当前用户授权医院做服务端隔离；
 * 查看、修改、删除均写入审计。
 */
public interface PatientService {

    /**
     * 分页列表：证件号、手机号、地址默认脱敏。
     */
    PageResult<PatientVO> page(PatientPageQuery query);

    /**
     * 详情：返回完整敏感字段，需 {@code patient:detail} 权限。
     */
    PatientVO detail(Long id);

    /**
     * 新增患者。
     */
    PatientVO create(PatientSaveRequest request);

    /**
     * 编辑患者（所属医院不可变更）。
     */
    PatientVO update(Long id, PatientSaveRequest request);

    /**
     * 逻辑删除患者。
     */
    void delete(Long id);
}
