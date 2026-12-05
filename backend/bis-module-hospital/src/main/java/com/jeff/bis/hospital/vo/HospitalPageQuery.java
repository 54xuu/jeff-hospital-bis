package com.jeff.bis.hospital.vo;

import com.jeff.bis.framework.common.PageParam;

/**
 * 医院分页查询条件。
 */
public class HospitalPageQuery extends PageParam {

    /**
     * 关键字：匹配医院编码或名称。
     */
    private String keyword;

    /**
     * 状态：1 启用 / 0 停用。
     */
    private Integer status;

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
