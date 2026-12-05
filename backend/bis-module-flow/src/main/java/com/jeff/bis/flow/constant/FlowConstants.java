package com.jeff.bis.flow.constant;

/**
 * 流程常量：状态与审核方式。
 */
public final class FlowConstants {

    /** 实例：审核中 */
    public static final String INSTANCE_RUNNING = "RUNNING";
    /** 实例：已通过 */
    public static final String INSTANCE_APPROVED = "APPROVED";
    /** 实例：已驳回 */
    public static final String INSTANCE_REJECTED = "REJECTED";
    /** 实例：已撤回 */
    public static final String INSTANCE_CANCELLED = "CANCELLED";

    /** 任务：待审 */
    public static final String TASK_PENDING = "PENDING";
    /** 任务：通过 */
    public static final String TASK_APPROVED = "APPROVED";
    /** 任务：驳回 */
    public static final String TASK_REJECTED = "REJECTED";
    /** 任务：被取消（节点已完成或流程已结束） */
    public static final String TASK_CANCELLED = "CANCELLED";

    /** 审核方式：任一通过即进入下一节点 */
    public static final String MODE_ANY = "ANY";
    /** 审核方式：全部通过才进入下一节点 */
    public static final String MODE_ALL = "ALL";

    /** 审核人类型：角色 */
    public static final String APPROVER_ROLE = "ROLE";
    /** 审核人类型：指定用户 */
    public static final String APPROVER_USER = "USER";

    private FlowConstants() {
    }
}
