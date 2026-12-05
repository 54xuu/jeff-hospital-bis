package com.jeff.bis.system.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 字典类型新增 / 编辑入参。
 *
 * @param id     兼容前端表单整体提交的 ID，服务端以路径参数为准
 * @param code   类型编码（创建后不可修改）
 * @param name   类型名称
 * @param status 状态：1 启用 / 0 停用
 * @param remark 备注
 */
public record DictTypeSaveRequest(
        Long id,
        @NotBlank(message = "类型编码不能为空")
        @Pattern(regexp = "^[a-z][a-z0-9_]{1,63}$",
                message = "类型编码只能为小写字母开头的小写字母、数字与下划线，长度 2~64")
        String code,
        @NotBlank(message = "类型名称不能为空")
        @Size(max = 64, message = "类型名称长度不能超过 64")
        String name,
        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,
        @Size(max = 255, message = "备注长度不能超过 255")
        String remark) {
}
