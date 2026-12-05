package com.jeff.bis.system.vo;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.write.style.ColumnWidth;

/**
 * 审计日志导出的一行（Excel 列名与顺序即字段顺序）。
 */
public class AuditExportRow {

    @ExcelProperty("发生时间")
    @ColumnWidth(22)
    private String createTime;

    @ExcelProperty("操作者")
    @ColumnWidth(16)
    private String operator;

    @ExcelProperty("动作")
    @ColumnWidth(20)
    private String action;

    @ExcelProperty("对象")
    @ColumnWidth(28)
    private String target;

    @ExcelProperty("结果")
    @ColumnWidth(10)
    private String result;

    @ExcelProperty("客户端 IP")
    @ColumnWidth(16)
    private String clientIp;

    @ExcelProperty("耗时(ms)")
    @ColumnWidth(10)
    private Integer durationMs;

    @ExcelProperty("补充说明")
    @ColumnWidth(40)
    private String detail;

    public String getCreateTime() {
        return createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getOperator() {
        return operator;
    }

    public void setOperator(String operator) {
        this.operator = operator;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getTarget() {
        return target;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public Integer getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Integer durationMs) {
        this.durationMs = durationMs;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }
}
