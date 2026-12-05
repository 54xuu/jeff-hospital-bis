package com.jeff.bis.lab.constant;

/**
 * 检验报告状态（示例模块）。
 */
public final class LabConstants {

    /** 业务类型，与 WF_DEFINITION.BIZ_TYPE 一致 */
    public static final String BIZ_TYPE = "lab_report";

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private LabConstants() {
    }
}
