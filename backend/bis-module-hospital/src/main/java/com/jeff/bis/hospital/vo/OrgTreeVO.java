package com.jeff.bis.hospital.vo;

import java.util.List;

/**
 * 组织机构树节点：医院 → 院区 → 科室。
 *
 * @param id        节点 ID
 * @param type      节点类型：ORG 医院 / CAMPUS 院区 / DEPT 科室
 * @param code      编码
 * @param name      名称
 * @param logoUrl   医院 Logo（院区沿用旧字段，通常为空）
 * @param status    状态：1 启用 / 0 停用
 * @param sortOrder 排序号
 * @param level     医院等级（院区节点）
 * @param nature    医院性质（院区节点）
 * @param address   地址（医院 / 院区）
 * @param phone     联系电话（医院 / 院区）
 * @param bedCount  床位数（院区节点）
 * @param deptType  科室类型（科室节点）
 * @param leader    负责人（科室节点）
 * @param remark    备注
 * @param children  子节点
 */
public record OrgTreeVO(
        Long id,
        String type,
        String code,
        String name,
        String logoUrl,
        Integer status,
        Integer sortOrder,
        String level,
        String nature,
        String address,
        String phone,
        Integer bedCount,
        String deptType,
        String leader,
        String remark,
        List<OrgTreeVO> children) {

    /** 医院节点 */
    public static OrgTreeVO org(com.jeff.bis.hospital.entity.HospitalOrgDO entity, List<OrgTreeVO> children) {
        return new OrgTreeVO(entity.getId(), "ORG", entity.getCode(), entity.getName(), entity.getLogoUrl(),
                entity.getStatus(), entity.getSortOrder(), null, null, entity.getAddress(), entity.getPhone(),
                null, null, null, entity.getRemark(), children);
    }
}
