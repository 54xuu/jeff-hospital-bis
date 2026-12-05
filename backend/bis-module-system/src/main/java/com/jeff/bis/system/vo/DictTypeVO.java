package com.jeff.bis.system.vo;

import java.time.LocalDateTime;

/**
 * 字典类型返回结构。
 */
public record DictTypeVO(
        Long id,
        String code,
        String name,
        Integer status,
        String remark,
        LocalDateTime createTime) {
}
