package com.jeff.bis.patient.vo;

import com.jeff.bis.framework.common.PageParam;

/**
 * 患者分页查询条件。
 */
public class PatientPageQuery extends PageParam {

    /**
     * 医院 ID：指定时校验访问权并只返回该医院的患者。
     */
    private Long hospitalId;

    /**
     * 关键字：匹配姓名、患者编号、证件号或手机号。
     */
    private String keyword;

    /**
     * 状态：1 启用 / 0 停用。
     */
    private Integer status;

    public Long getHospitalId() {
        return hospitalId;
    }

    public void setHospitalId(Long hospitalId) {
        this.hospitalId = hospitalId;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
