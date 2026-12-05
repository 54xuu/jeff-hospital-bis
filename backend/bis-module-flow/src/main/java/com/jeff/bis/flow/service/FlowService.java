package com.jeff.bis.flow.service;

import com.jeff.bis.flow.vo.DefinitionSaveRequest;
import com.jeff.bis.flow.vo.FlowDefinitionVO;
import com.jeff.bis.flow.vo.FlowInstanceVO;
import com.jeff.bis.flow.vo.FlowSubmitRequest;
import com.jeff.bis.flow.vo.FlowTaskVO;
import com.jeff.bis.framework.common.PageResult;

import java.util.List;

/**
 * 审核工作流：流程定义、提交、审核、撤回与查询。
 */
public interface FlowService {

    List<FlowDefinitionVO> definitions();

    FlowDefinitionVO saveDefinition(DefinitionSaveRequest request);

    /**
     * 提交审核：创建实例并生成第一个节点的审核任务。
     */
    FlowInstanceVO submit(FlowSubmitRequest request);

    /**
     * 通过：任一通过即进入下一节点 / 全部通过才进入下一节点。
     */
    FlowInstanceVO approve(Long taskId, String comment);

    /**
     * 批量通过；返回失败项说明（成功项已生效）。
     */
    List<String> batchApprove(List<Long> taskIds, String comment);

    /**
     * 驳回：流程直接结束，通知业务方。
     */
    FlowInstanceVO reject(Long taskId, String comment);

    /**
     * 撤回：仅发起人、仅审核中的流程。
     */
    FlowInstanceVO withdraw(Long instanceId);

    PageResult<FlowTaskVO> todo(long pageNo, long pageSize);

    PageResult<FlowTaskVO> done(long pageNo, long pageSize);

    PageResult<FlowInstanceVO> mine(long pageNo, long pageSize);

    FlowInstanceVO detail(Long instanceId);

    /**
     * 按业务单据查询流程实例（不存在返回空）。
     */
    FlowInstanceVO byBiz(String bizType, String bizId);
}
