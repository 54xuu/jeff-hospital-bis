package com.jeff.bis.system.vo;

import com.jeff.bis.framework.common.PageParam;

/**
 * 用户分页查询条件。
 */
public class SysUserPageQuery extends PageParam {

    /**
     * 关键字：匹配用户名或显示名。
     */
    private String keyword;

    /**
     * 状态：1 启用 / 0 停用。
     */
    private Integer status;

    /**
     * 医院 ID：只返回已绑定该医院的用户。
     */
    private Long hospitalId;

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

    public Long getHospitalId() {
        return hospitalId;
    }

    public void setHospitalId(Long hospitalId) {
        this.hospitalId = hospitalId;
    }
}
