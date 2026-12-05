package com.jeff.bis.system.vo;

/**
 * 字典数据返回结构。
 */
public record DictDataVO(
        Long id,
        String typeCode,
        String value,
        String label,
        Integer sortOrder,
        Integer status,
        String remark) {
}
