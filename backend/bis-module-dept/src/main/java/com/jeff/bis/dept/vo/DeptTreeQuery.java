package com.jeff.bis.dept.vo;

/**
 * 科室树查询条件。
 */
public class DeptTreeQuery {

    /**
     * 医院 ID：指定时校验访问权并只返回该医院的科室；不指定时返回当前用户可见范围内的全部科室。
     */
    private Long hospitalId;

    /**
     * 关键字：匹配科室编码或名称。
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
