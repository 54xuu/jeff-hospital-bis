package com.jeff.bis.lab.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 检验报告录入 / 修改入参。
 *
 * @param id          兼容前端表单整体提交的 ID
 * @param hospitalId  所属医院
 * @param applyNo     申请单号（不存在时自动创建申请单）
 * @param patientName 患者姓名
 * @param reportNo    报告号
 * @param conclusion  结论
 * @param items       明细
 */
public record LabReportSaveRequest(
        Long id,
        @NotNull(message = "所属医院不能为空")
        Long hospitalId,
        @NotBlank(message = "申请单号不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,32}$", message = "申请单号只能包含字母、数字、下划线与中划线，长度 2~32")
        String applyNo,
        @NotBlank(message = "患者姓名不能为空")
        @Size(max = 64, message = "患者姓名不能超过 64")
        String patientName,
        @NotBlank(message = "报告号不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,32}$", message = "报告号只能包含字母、数字、下划线与中划线，长度 2~32")
        String reportNo,
        @Size(max = 1000, message = "结论不能超过 1000")
        String conclusion,
        @NotEmpty(message = "至少录入一条检验明细")
        @Valid
        List<Item> items) {

    /**
     * 明细入参。
     */
    public record Item(
            @NotBlank(message = "项目名称不能为空")
            @Size(max = 128, message = "项目名称不能超过 128")
            String itemName,
            @Size(max = 128, message = "结果值不能超过 128")
            String resultValue,
            @Size(max = 32, message = "单位不能超过 32")
            String unit,
            @Size(max = 128, message = "参考范围不能超过 128")
            String referenceRange,
            Integer sortOrder) {
    }
}
