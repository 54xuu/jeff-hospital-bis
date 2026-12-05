package com.jeff.bis.flow.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 提交审核入参。
 *
 * @param bizType 业务类型
 * @param bizId   业务单据 ID
 * @param remark  提交说明
 */
public record FlowSubmitRequest(
        @NotBlank(message = "业务类型不能为空")
        String bizType,
        @NotBlank(message = "业务单据不能为空")
        String bizId,
        @Size(max = 500, message = "提交说明不能超过 500")
        String remark) {
}
