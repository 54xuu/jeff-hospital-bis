package com.jeff.bis.hospital.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 医院（顶层组织机构）新增 / 编辑入参。
 *
 * @param code      医院编码（全局唯一）
 * @param name      医院名称
 * @param address   地址
 * @param phone     联系电话
 * @param sortOrder 排序号
 * @param status    状态：1 启用 / 0 停用，缺省启用
 * @param logoUrl   医院 Logo：外部 http(s) 地址或站内路径
 * @param remark    备注
 */
public record HospitalOrgSaveRequest(

        @NotBlank(message = "医院编码不能为空")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,32}$",
                message = "医院编码只能包含字母、数字、下划线与中划线，长度 2~32")
        String code,

        @NotBlank(message = "医院名称不能为空")
        @Size(max = 128, message = "医院名称长度不能超过 128")
        String name,

        @Size(max = 255, message = "地址长度不能超过 255")
        String address,

        @Size(max = 32, message = "联系电话长度不能超过 32")
        String phone,

        @Min(value = 0, message = "排序号不能为负数")
        @Max(value = 999999, message = "排序号不能超过 999999")
        Integer sortOrder,

        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status,

        @Size(max = 512, message = "Logo 地址长度不能超过 512")
        @Pattern(regexp = "^(https?://\\S+|/\\S+)?$",
                message = "Logo 只支持 http(s) 链接或站内路径")
        String logoUrl,

        @Size(max = 255, message = "备注长度不能超过 255")
        String remark) {
}
