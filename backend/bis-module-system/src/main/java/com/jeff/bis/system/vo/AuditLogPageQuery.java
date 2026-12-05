package com.jeff.bis.system.vo;

import com.jeff.bis.framework.common.PageParam;

/**
 * 审计日志分页查询条件。
 */
public class AuditLogPageQuery extends PageParam {

    /**
     * 关键字：匹配操作者、动作或对象标识。
     */
    private String keyword;

    /**
     * 动作标识（精确匹配）。
     */
    private String action;

    /**
     * 结果：SUCCESS / FAILURE。
     */
    private String result;

    /**
     * 开始时间，支持 {@code yyyy-MM-dd HH:mm:ss}、{@code yyyy-MM-dd} 与 ISO 日期时间。
     */
    private String startTime;

    /**
     * 结束时间，格式同 {@link #startTime}。
     */
    private String endTime;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getStartTime() {
        return startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }
}
