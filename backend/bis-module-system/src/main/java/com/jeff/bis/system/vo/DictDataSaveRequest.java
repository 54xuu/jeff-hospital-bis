package com.jeff.bis.system.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 字典数据新增 / 编辑入参。
 *
 * @param id       兼容前端表单整体提交的 ID，服务端以路径参数为准
 * @param typeCode 所属字典类型编码
 * @param value    字典值（存库编码）
 * @param label    显示文本
 * @param sortOrder 排序号
 * @param status   状态：1 启用 / 0 停用
 * @param remark   备注
 */
public record DictDataSaveRequest(
        Long id,
        @NotBlank(message = "所属字典类型不能为空")
        String typeCode,
        @NotBlank(message = "字典值不能为空")
        @Size(max = 64, message = "字典值长度不能超过 64")
        String value,
        @NotBlank(message = "显示文本不能为空")
        @Size(max = 128, message = "显示文本长度不能超过 128")
        String label,
        @Min(value = 0, message = "排序号不能为负数")
        @Max(value = 999999, message = "排序号不能超过 999999")
        Integer sortOrder,
        @NotNull(message = "状态不能为空")
        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,
        @Size(max = 255, message = "备注长度不能超过 255")
        String remark) {
}
