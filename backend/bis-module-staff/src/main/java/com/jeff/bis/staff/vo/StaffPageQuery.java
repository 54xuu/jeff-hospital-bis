package com.jeff.bis.staff.vo;

import com.jeff.bis.framework.common.PageParam;

/**
 * 员工分页查询条件。
 */
public class StaffPageQuery extends PageParam {

    /** 医院 ID：指定时校验访问权并只返回该医院员工 */
    private Long hospitalId;
    /** 科室 ID */
    private Long deptId;
    /** 关键字：工号、姓名或拼音码 */
    private String keyword;
    /** 状态：1 在职 / 0 离职 */
    private Integer status;

    public Long getHospitalId() {
        return hospitalId;
    }

    public void setHospitalId(Long hospitalId) {
        this.hospitalId = hospitalId;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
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
