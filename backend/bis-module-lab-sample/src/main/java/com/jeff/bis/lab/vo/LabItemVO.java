package com.jeff.bis.lab.vo;

/**
 * 检验明细。
 */
public record LabItemVO(Long id, String itemName, String resultValue, String unit, String referenceRange,
                        Integer sortOrder) {
}
