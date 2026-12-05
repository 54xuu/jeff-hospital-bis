package com.jeff.bis.flow.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程定义（含节点）。
 */
public record FlowDefinitionVO(
        Long id,
        String bizType,
        String name,
        Integer status,
        String remark,
        List<FlowNodeVO> nodes,
        LocalDateTime createTime) {
}
