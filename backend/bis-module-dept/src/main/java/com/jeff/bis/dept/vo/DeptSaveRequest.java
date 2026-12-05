package com.jeff.bis.dept.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 科室新增 / 编辑入参。
 *
 * @param hospitalId 所属医院 ID（编辑时不可变更）
 * @param code       科室编码（院内唯一）
 * @param name       科室名称
 * @param type       科室类型：clinical 临床 / medical 医技 / admin 行政 / other 其他
 * @param parentId   上级科室 ID（空表示顶级科室）
 * @param leader     负责人
 * @param sortOrder  排序号
 * @param status     状态：1 启用 / 0 停用，缺省启用
 * @param remark     备注
 */
public record DeptSaveRequest(

        @NotNull(message = "所属医院不能为空")
        Long hospitalId,

        @NotBlank(message = "科室编码不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,32}$",
                message = "科室编码只能包含字母、数字、下划线与中划线，长度 2~32")
        String code,

        @NotBlank(message = "科室名称不能为空")
        @Size(max = 128, message = "科室名称长度不能超过 128")
        String name,

        @Pattern(regexp = "^(clinical|medical|admin|other)$",
                message = "科室类型只能为 clinical、medical、admin 或 other")
        String type,

        Long parentId,

        @Size(max = 64, message = "负责人长度不能超过 64")
        String leader,

        @Min(value = 0, message = "排序号不能为负数")
        @Max(value = 999999, message = "排序号不能超过 999999")
        Integer sortOrder,

        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,

        @Size(max = 255, message = "备注长度不能超过 255")
        String remark) {
}
