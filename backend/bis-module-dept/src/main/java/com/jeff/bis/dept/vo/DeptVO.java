package com.jeff.bis.dept.vo;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 科室返回结构（树形节点）。
 *
 * <p>顶层节点由 {@code children} 承载下级科室；上级科室不存在或被条件过滤掉的节点按顶级节点返回。
 */
public class DeptVO {

    private final Long id;
    private final Long hospitalId;
    private final String code;
    private final String name;
    private final String type;
    private final Long parentId;
    private final String leader;
    private final Integer sortOrder;
    private final Integer status;
    private final String remark;
    private final LocalDateTime createTime;
    private final List<DeptVO> children = new ArrayList<>();

    public DeptVO(Long id,
                  Long hospitalId,
                  String code,
                  String name,
                  String type,
                  Long parentId,
                  String leader,
                  Integer sortOrder,
                  Integer status,
                  String remark,
                  LocalDateTime createTime) {
        this.id = id;
        this.hospitalId = hospitalId;
        this.code = code;
        this.name = name;
        this.type = type;
        this.parentId = parentId;
        this.leader = leader;
        this.sortOrder = sortOrder;
        this.status = status;
        this.remark = remark;
        this.createTime = createTime;
    }

    public Long getId() {
        return id;
    }

    public Long getHospitalId() {
        return hospitalId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public Long getParentId() {
        return parentId;
    }

    public String getLeader() {
        return leader;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public Integer getStatus() {
        return status;
    }

    public String getRemark() {
        return remark;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public List<DeptVO> getChildren() {
        return children;
    }
}
