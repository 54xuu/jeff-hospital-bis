package com.jeff.bis.flow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 流程节点（{@code WF_NODE}）。
 */
@TableName("WF_NODE")
public class WfNodeDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long definitionId;
    private Integer seqNo;
    private String name;
    private String approveMode;
    private String approverType;
    private String approverValue;
    private Integer allowSelfApprove;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getDefinitionId() {
        return definitionId;
    }

    public void setDefinitionId(Long definitionId) {
        this.definitionId = definitionId;
    }

    public Integer getSeqNo() {
        return seqNo;
    }

    public void setSeqNo(Integer seqNo) {
        this.seqNo = seqNo;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getApproveMode() {
        return approveMode;
    }

    public void setApproveMode(String approveMode) {
        this.approveMode = approveMode;
    }

    public String getApproverType() {
        return approverType;
    }

    public void setApproverType(String approverType) {
        this.approverType = approverType;
    }

    public String getApproverValue() {
        return approverValue;
    }

    public void setApproverValue(String approverValue) {
        this.approverValue = approverValue;
    }

    public Integer getAllowSelfApprove() {
        return allowSelfApprove;
    }

    public void setAllowSelfApprove(Integer allowSelfApprove) {
        this.allowSelfApprove = allowSelfApprove;
    }

}
