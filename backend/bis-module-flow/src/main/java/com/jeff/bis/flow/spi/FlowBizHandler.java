package com.jeff.bis.flow.spi;

/**
 * 业务接入点：业务模块实现本接口后，单据即可走通用审核流程。
 *
 * <p>业务模块只依赖 {@code bis-module-flow}，由引擎在提交、通过、驳回、撤回时回调；
 * 业务表的状态字段由业务模块自己维护，引擎不直接改业务数据。
 */
public interface FlowBizHandler {

    /**
     * 业务类型，与 {@code WF_DEFINITION.BIZ_TYPE} 一致。
     */
    String bizType();

    /**
     * 单据所属医院。
     *
     * <p>流程实例的医院取业务单据的医院，而不是发起人的默认医院：超级管理员没有绑定医院时也能提交，
     * 且跨院代办的单据会落在正确的医院范围里。
     */
    Long hospitalId(String bizId);

    /**
     * 提交前的业务校验（例如报告必须已录入、状态必须是草稿）。
     *
     * @param bizId      业务单据 ID
     * @param hospitalId 所属医院
     * @throws com.jeff.bis.framework.common.BizException 不满足提交条件时抛出
     */
    void validateSubmit(String bizId, Long hospitalId);

    /**
     * 单据标题，用于待办列表展示。
     */
    String title(String bizId);

    /**
     * 流程全部通过时回调。
     */
    void onApproved(String bizId);

    /**
     * 流程被驳回时回调。
     *
     * @param comment 驳回意见
     */
    void onRejected(String bizId, String comment);

    /**
     * 发起人撤回时回调。
     */
    void onWithdrawn(String bizId);
}
