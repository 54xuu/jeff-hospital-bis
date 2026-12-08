package com.jeff.bis.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 角色与组织机构的数据范围关联（{@code SYS_ROLE_ORG}）。
 *
 * <p>严格模式：角色未绑定任何机构时不贡献数据范围。
 */
@TableName("SYS_ROLE_ORG")
public class SysRoleOrgDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long roleId;
    /** 机构类型：ORG 医院 / CAMPUS 院区 / DEPT 科室 */
    private String orgType;
    private Long orgId;
    private String createBy;
    private LocalDateTime createTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getRoleId() {
        return roleId;
    }

    public void setRoleId(Long roleId) {
        this.roleId = roleId;
    }

    public String getOrgType() {
        return orgType;
    }

    public void setOrgType(String orgType) {
        this.orgType = orgType;
    }

    public Long getOrgId() {
        return orgId;
    }

    public void setOrgId(Long orgId) {
        this.orgId = orgId;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
