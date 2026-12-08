package com.jeff.bis.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jeff.bis.flow.constant.FlowConstants;
import com.jeff.bis.flow.entity.WfDefinitionDO;
import com.jeff.bis.flow.entity.WfInstanceDO;
import com.jeff.bis.flow.entity.WfNodeDO;
import com.jeff.bis.flow.entity.WfTaskDO;
import com.jeff.bis.flow.mapper.WfDefinitionMapper;
import com.jeff.bis.flow.mapper.WfInstanceMapper;
import com.jeff.bis.flow.mapper.WfNodeMapper;
import com.jeff.bis.flow.mapper.WfTaskMapper;
import com.jeff.bis.flow.service.FlowService;
import com.jeff.bis.flow.spi.FlowBizHandler;
import com.jeff.bis.flow.vo.DefinitionSaveRequest;
import com.jeff.bis.flow.vo.FlowDefinitionVO;
import com.jeff.bis.flow.vo.FlowInstanceVO;
import com.jeff.bis.flow.vo.FlowNodeVO;
import com.jeff.bis.flow.vo.FlowSubmitRequest;
import com.jeff.bis.flow.vo.FlowTaskVO;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 审核工作流实现。
 *
 * <p>状态机：提交 → RUNNING（生成第一节点任务）→ 任一/全部通过 → 下一节点或 APPROVED；
 * 任一节点驳回 → REJECTED；发起人撤回 → CANCELLED。任务与实例都带版本号，
 * 更新时以版本为条件，并发重复审核只有一次生效。
 *
 * <p>审核人：提交时按节点配置（角色或指定用户）展开成具体用户并冻结在任务上，
 * 之后角色变更不影响在途流程；发起人不审自己的单据（节点未开启自我审核时自动排除）。
 */
@Service
public class FlowServiceImpl implements FlowService {

    private static final int STATUS_ENABLED = 1;

    private final WfDefinitionMapper definitionMapper;
    private final WfNodeMapper nodeMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final CurrentUserService currentUserService;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserMapper userMapper;
    private final Map<String, FlowBizHandler> handlers;

    public FlowServiceImpl(WfDefinitionMapper definitionMapper,
                           WfNodeMapper nodeMapper,
                           WfInstanceMapper instanceMapper,
                           WfTaskMapper taskMapper,
                           CurrentUserService currentUserService,
                           SysRoleMapper roleMapper,
                           SysUserRoleMapper userRoleMapper,
                           SysUserMapper userMapper,
                           List<FlowBizHandler> handlerList) {
        this.definitionMapper = definitionMapper;
        this.nodeMapper = nodeMapper;
        this.instanceMapper = instanceMapper;
        this.taskMapper = taskMapper;
        this.currentUserService = currentUserService;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.userMapper = userMapper;
        this.handlers = handlerList.stream()
                .collect(Collectors.toMap(FlowBizHandler::bizType, Function.identity(), (first, second) -> first));
    }

    @Override
    public List<FlowDefinitionVO> definitions() {
        return definitionMapper.selectList(new LambdaQueryWrapper<WfDefinitionDO>()
                        .orderByAsc(WfDefinitionDO::getBizType))
                .stream()
                .map(definition -> toDefinitionVO(definition, nodesOf(definition.getId())))
                .toList();
    }

    @Override
    @Transactional
    public FlowDefinitionVO saveDefinition(DefinitionSaveRequest request) {
        String bizType = request.bizType().trim();
        WfDefinitionDO definition = definitionMapper.selectOne(new LambdaQueryWrapper<WfDefinitionDO>()
                .eq(WfDefinitionDO::getBizType, bizType));
        LocalDateTime now = LocalDateTime.now();
        if (definition == null) {
            definition = new WfDefinitionDO();
            definition.setBizType(bizType);
            definition.setDeleted(0);
            definition.setCreateBy(currentUsername());
            definition.setCreateTime(now);
            definition.setName(request.name().trim());
            definition.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
            definition.setRemark(trimToNull(request.remark()));
            definitionMapper.insert(definition);
        } else {
            definitionMapper.update(null, new LambdaUpdateWrapper<WfDefinitionDO>()
                    .eq(WfDefinitionDO::getId, definition.getId())
                    .set(WfDefinitionDO::getName, request.name().trim())
                    .set(WfDefinitionDO::getStatus, request.status() == null
                            ? definition.getStatus() : request.status())
                    .set(WfDefinitionDO::getRemark, trimToNull(request.remark()))
                    .set(WfDefinitionDO::getUpdateBy, currentUsername())
                    .set(WfDefinitionDO::getUpdateTime, now));
            nodeMapper.delete(new LambdaQueryWrapper<WfNodeDO>()
                    .eq(WfNodeDO::getDefinitionId, definition.getId()));
        }
        for (DefinitionSaveRequest.Node node : request.nodes()) {
            WfNodeDO entity = new WfNodeDO();
            entity.setDefinitionId(definition.getId());
            entity.setSeqNo(node.seqNo());
            entity.setName(node.name().trim());
            entity.setApproveMode(node.approveMode());
            entity.setApproverType(node.approverType());
            entity.setApproverValue(node.approverValue().trim());
            entity.setAllowSelfApprove(Boolean.TRUE.equals(node.allowSelfApprove()) ? 1 : 0);
            nodeMapper.insert(entity);
        }
        return toDefinitionVO(definitionMapper.selectById(definition.getId()),
                nodesOf(definition.getId()));
    }

    @Override
    @Transactional
    public FlowInstanceVO submit(FlowSubmitRequest request) {
        String bizType = request.bizType().trim();
        String bizId = request.bizId().trim();
        FlowBizHandler handler = requireHandler(bizType);
        WfDefinitionDO definition = definitionMapper.selectOne(new LambdaQueryWrapper<WfDefinitionDO>()
                .eq(WfDefinitionDO::getBizType, bizType)
                .eq(WfDefinitionDO::getStatus, STATUS_ENABLED));
        if (definition == null) {
            throw new BizException(ErrorCode.CONFLICT, "业务类型未配置启用的审核流程：" + bizType);
        }
        WfInstanceDO running = instanceMapper.selectOne(new LambdaQueryWrapper<WfInstanceDO>()
                .eq(WfInstanceDO::getBizType, bizType)
                .eq(WfInstanceDO::getBizId, bizId)
                .eq(WfInstanceDO::getStatus, FlowConstants.INSTANCE_RUNNING));
        if (running != null) {
            throw new BizException(ErrorCode.CONFLICT, "该单据已在审核中，请勿重复提交");
        }
        LoginUser user = currentUserService.requireCurrentUser();
        Long hospitalId = handler.hospitalId(bizId);
        if (hospitalId == null) {
            throw new BizException(ErrorCode.CONFLICT, "业务单据未提供所属医院，无法提交审核");
        }
        handler.validateSubmit(bizId, hospitalId);
        List<WfNodeDO> nodes = nodesOf(definition.getId());
        if (nodes.isEmpty()) {
            throw new BizException(ErrorCode.CONFLICT, "流程未配置节点，无法提交");
        }
        WfNodeDO first = nodes.get(0);
        WfInstanceDO instance = new WfInstanceDO();
        instance.setBizType(bizType);
        instance.setBizId(bizId);
        instance.setDefinitionId(definition.getId());
        instance.setHospitalId(hospitalId);
        // 发起人所属科室：科室级数据范围据此收窄；无员工档案时留空
        instance.setDeptId(currentUserService.currentDeptId());
        instance.setTitle(handler.title(bizId));
        instance.setStatus(FlowConstants.INSTANCE_RUNNING);
        instance.setCurrentSeq(first.getSeqNo());
        instance.setInitiatorId(user.getUserId());
        instance.setInitiatorName(user.getDisplayName());
        instance.setSubmitTime(LocalDateTime.now());
        instance.setVersion(0);
        instance.setRemark(trimToNull(request.remark()));
        instanceMapper.insert(instance);
        createTasks(instance, first, user);
        return toInstanceVO(instance, false);
    }

    @Override
    @Transactional
    public FlowInstanceVO approve(Long taskId, String comment) {
        LoginUser user = currentUserService.requireCurrentUser();
        WfTaskDO task = requirePendingTask(taskId, user.getUserId());
        WfInstanceDO instance = requireRunningInstance(task.getInstanceId());
        markTask(task, FlowConstants.TASK_APPROVED, comment, user);
        WfNodeDO node = nodeMapper.selectById(task.getNodeId());
        boolean nodeFinished = FlowConstants.MODE_ANY.equals(node.getApproveMode())
                || noPendingTasks(instance.getId(), instance.getCurrentSeq());
        if (!nodeFinished) {
            return toInstanceVO(instanceMapper.selectById(instance.getId()), false);
        }
        cancelPendingTasks(instance.getId(), instance.getCurrentSeq());
        List<WfNodeDO> nodes = nodesOf(instance.getDefinitionId());
        WfNodeDO next = nodes.stream()
                .filter(candidate -> candidate.getSeqNo() > instance.getCurrentSeq())
                .findFirst()
                .orElse(null);
        if (next == null) {
            finishInstance(instance, FlowConstants.INSTANCE_APPROVED);
            requireHandler(instance.getBizType()).onApproved(instance.getBizId());
        } else {
            instanceMapper.update(null, new LambdaUpdateWrapper<WfInstanceDO>()
                    .eq(WfInstanceDO::getId, instance.getId())
                    .eq(WfInstanceDO::getVersion, instance.getVersion())
                    .set(WfInstanceDO::getCurrentSeq, next.getSeqNo())
                    .set(WfInstanceDO::getVersion, instance.getVersion() + 1));
            createTasks(instance, next, user);
        }
        return toInstanceVO(instanceMapper.selectById(instance.getId()), false);
    }

    @Override
    public List<String> batchApprove(List<Long> taskIds, String comment) {
        List<String> failures = new ArrayList<>();
        for (Long taskId : taskIds) {
            try {
                approve(taskId, comment);
            } catch (RuntimeException ex) {
                failures.add("任务 " + taskId + "：" + ex.getMessage());
            }
        }
        return failures;
    }

    @Override
    @Transactional
    public FlowInstanceVO reject(Long taskId, String comment) {
        LoginUser user = currentUserService.requireCurrentUser();
        WfTaskDO task = requirePendingTask(taskId, user.getUserId());
        WfInstanceDO instance = requireRunningInstance(task.getInstanceId());
        markTask(task, FlowConstants.TASK_REJECTED, comment, user);
        cancelPendingTasks(instance.getId(), instance.getCurrentSeq());
        finishInstance(instance, FlowConstants.INSTANCE_REJECTED);
        requireHandler(instance.getBizType()).onRejected(instance.getBizId(), comment);
        return toInstanceVO(instanceMapper.selectById(instance.getId()), false);
    }

    @Override
    @Transactional
    public FlowInstanceVO withdraw(Long instanceId) {
        LoginUser user = currentUserService.requireCurrentUser();
        WfInstanceDO instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "流程不存在");
        }
        if (!user.getUserId().equals(instance.getInitiatorId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有发起人可以撤回");
        }
        if (!FlowConstants.INSTANCE_RUNNING.equals(instance.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "只有审核中的流程可以撤回");
        }
        cancelPendingTasks(instance.getId(), instance.getCurrentSeq());
        finishInstance(instance, FlowConstants.INSTANCE_CANCELLED);
        requireHandler(instance.getBizType()).onWithdrawn(instance.getBizId());
        return toInstanceVO(instanceMapper.selectById(instance.getId()), false);
    }

    @Override
    public PageResult<FlowTaskVO> todo(long pageNo, long pageSize) {
        LoginUser user = currentUserService.requireCurrentUser();
        Page<WfTaskDO> page = taskMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<WfTaskDO>()
                        .eq(WfTaskDO::getApproverUserId, user.getUserId())
                        .eq(WfTaskDO::getStatus, FlowConstants.TASK_PENDING)
                        .orderByDesc(WfTaskDO::getCreateTime));
        return PageResult.of(page.getRecords().stream().map(this::toTaskVO).toList(), page.getTotal());
    }

    @Override
    public PageResult<FlowTaskVO> done(long pageNo, long pageSize) {
        LoginUser user = currentUserService.requireCurrentUser();
        Page<WfTaskDO> page = taskMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<WfTaskDO>()
                        .eq(WfTaskDO::getApproverUserId, user.getUserId())
                        .in(WfTaskDO::getStatus, FlowConstants.TASK_APPROVED, FlowConstants.TASK_REJECTED)
                        .orderByDesc(WfTaskDO::getHandleTime));
        return PageResult.of(page.getRecords().stream().map(this::toTaskVO).toList(), page.getTotal());
    }

    @Override
    public PageResult<FlowInstanceVO> mine(long pageNo, long pageSize) {
        LoginUser user = currentUserService.requireCurrentUser();
        Page<WfInstanceDO> page = instanceMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<WfInstanceDO>()
                        .eq(WfInstanceDO::getInitiatorId, user.getUserId())
                        .orderByDesc(WfInstanceDO::getSubmitTime));
        return PageResult.of(page.getRecords().stream()
                .map(instance -> toInstanceVO(instance, false)).toList(), page.getTotal());
    }

    @Override
    public FlowInstanceVO detail(Long instanceId) {
        WfInstanceDO instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "流程不存在");
        }
        return toInstanceVO(instance, true);
    }

    @Override
    public FlowInstanceVO byBiz(String bizType, String bizId) {
        WfInstanceDO instance = instanceMapper.selectOne(new LambdaQueryWrapper<WfInstanceDO>()
                .eq(WfInstanceDO::getBizType, bizType)
                .eq(WfInstanceDO::getBizId, bizId)
                .orderByDesc(WfInstanceDO::getSubmitTime)
                .last("FETCH FIRST 1 ROWS ONLY"));
        return instance == null ? null : toInstanceVO(instance, true);
    }

    // ---------- 内部实现 ----------

    /**
     * 按节点配置展开审核人并生成任务；发起人在未开启自我审核时被排除。
     */
    private void createTasks(WfInstanceDO instance, WfNodeDO node, LoginUser operator) {
        List<Long> approvers = resolveApprovers(node);
        if (!Integer.valueOf(1).equals(node.getAllowSelfApprove())) {
            approvers = approvers.stream().filter(id -> !id.equals(instance.getInitiatorId())).toList();
        }
        if (approvers.isEmpty()) {
            throw new BizException(ErrorCode.CONFLICT,
                    "节点「" + node.getName() + "」没有可用的审核人（请检查角色或指定用户）");
        }
        LocalDateTime now = LocalDateTime.now();
        for (Long approverId : approvers) {
            WfTaskDO task = new WfTaskDO();
            task.setInstanceId(instance.getId());
            task.setNodeId(node.getId());
            task.setSeqNo(node.getSeqNo());
            task.setNodeName(node.getName());
            task.setHospitalId(instance.getHospitalId());
            task.setDeptId(instance.getDeptId());
            task.setApproverUserId(approverId);
            task.setStatus(FlowConstants.TASK_PENDING);
            task.setCreateTime(now);
            task.setVersion(0);
            taskMapper.insert(task);
        }
    }

    /**
     * 审核人展开：ROLE 取该角色下的启用用户；USER 直接取用户 ID。
     *
     * <p>只查 {@code SYS_USER_ROLE} / {@code SYS_USER}，两者都是全局表，不受医院隔离影响。
     */
    private List<Long> resolveApprovers(WfNodeDO node) {
        String value = node.getApproverValue().trim();
        if (FlowConstants.APPROVER_USER.equals(node.getApproverType())) {
            try {
                return List.of(Long.parseLong(value));
            } catch (NumberFormatException ex) {
                throw new BizException(ErrorCode.CONFLICT, "指定用户的 ID 不合法：" + value);
            }
        }
        return approverIdsOfRole(value);
    }

    /**
     * 角色下的启用用户；由 system 模块提供查询（含角色启用校验）。
     */
    private List<Long> approverIdsOfRole(String roleCode) {
        SysRoleDO role = roleMapper.selectOne(new LambdaQueryWrapper<SysRoleDO>()
                .eq(SysRoleDO::getCode, roleCode)
                .eq(SysRoleDO::getStatus, STATUS_ENABLED));
        if (role == null) {
            throw new BizException(ErrorCode.CONFLICT, "审核角色不存在或已停用：" + roleCode);
        }
        List<Long> userIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRoleDO>()
                        .eq(SysUserRoleDO::getRoleId, role.getId()))
                .stream().map(SysUserRoleDO::getUserId).distinct().toList();
        if (userIds.isEmpty()) {
            throw new BizException(ErrorCode.CONFLICT, "角色「" + roleCode + "」下没有启用的用户");
        }
        List<Long> enabled = userMapper.selectList(new LambdaQueryWrapper<SysUserDO>()
                        .in(SysUserDO::getId, userIds)
                        .eq(SysUserDO::getStatus, STATUS_ENABLED))
                .stream().map(SysUserDO::getId).toList();
        if (enabled.isEmpty()) {
            throw new BizException(ErrorCode.CONFLICT, "角色「" + roleCode + "」下没有启用的用户");
        }
        return enabled;
    }

    private boolean noPendingTasks(Long instanceId, int seqNo) {
        return taskMapper.selectCount(new LambdaQueryWrapper<WfTaskDO>()
                .eq(WfTaskDO::getInstanceId, instanceId)
                .eq(WfTaskDO::getSeqNo, seqNo)
                .eq(WfTaskDO::getStatus, FlowConstants.TASK_PENDING)) == 0;
    }

    private void cancelPendingTasks(Long instanceId, int seqNo) {
        List<WfTaskDO> pending = taskMapper.selectList(new LambdaQueryWrapper<WfTaskDO>()
                .eq(WfTaskDO::getInstanceId, instanceId)
                .eq(WfTaskDO::getStatus, FlowConstants.TASK_PENDING));
        for (WfTaskDO task : pending) {
            taskMapper.update(null, new LambdaUpdateWrapper<WfTaskDO>()
                    .eq(WfTaskDO::getId, task.getId())
                    .eq(WfTaskDO::getVersion, task.getVersion())
                    .set(WfTaskDO::getStatus, FlowConstants.TASK_CANCELLED)
                    .set(WfTaskDO::getVersion, task.getVersion() + 1));
        }
    }

    private void markTask(WfTaskDO task, String status, String comment, LoginUser user) {
        int updated = taskMapper.update(null, new LambdaUpdateWrapper<WfTaskDO>()
                .eq(WfTaskDO::getId, task.getId())
                .eq(WfTaskDO::getVersion, task.getVersion())
                .eq(WfTaskDO::getStatus, FlowConstants.TASK_PENDING)
                .set(WfTaskDO::getStatus, status)
                .set(WfTaskDO::getCommentText, truncate(comment))
                .set(WfTaskDO::getHandleTime, LocalDateTime.now())
                .set(WfTaskDO::getApproverName, user.getDisplayName())
                .set(WfTaskDO::getVersion, task.getVersion() + 1));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该任务已被处理，请刷新后重试");
        }
    }

    private void finishInstance(WfInstanceDO instance, String status) {
        int updated = instanceMapper.update(null, new LambdaUpdateWrapper<WfInstanceDO>()
                .eq(WfInstanceDO::getId, instance.getId())
                .eq(WfInstanceDO::getVersion, instance.getVersion())
                .set(WfInstanceDO::getStatus, status)
                .set(WfInstanceDO::getEndTime, LocalDateTime.now())
                .set(WfInstanceDO::getVersion, instance.getVersion() + 1));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "流程状态已变化，请刷新后重试");
        }
    }

    private WfTaskDO requirePendingTask(Long taskId, Long userId) {
        WfTaskDO task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审核任务不存在");
        }
        if (!FlowConstants.TASK_PENDING.equals(task.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "该任务已处理");
        }
        if (!userId.equals(task.getApproverUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不是您的审核任务");
        }
        return task;
    }

    private WfInstanceDO requireRunningInstance(Long instanceId) {
        WfInstanceDO instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "流程不存在");
        }
        if (!FlowConstants.INSTANCE_RUNNING.equals(instance.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "流程已结束");
        }
        return instance;
    }

    private FlowBizHandler requireHandler(String bizType) {
        FlowBizHandler handler = handlers.get(bizType);
        if (handler == null) {
            throw new BizException(ErrorCode.CONFLICT, "业务类型未接入审核流程：" + bizType);
        }
        return handler;
    }

    private List<WfNodeDO> nodesOf(Long definitionId) {
        return nodeMapper.selectList(new LambdaQueryWrapper<WfNodeDO>()
                .eq(WfNodeDO::getDefinitionId, definitionId)
                .orderByAsc(WfNodeDO::getSeqNo));
    }

    private FlowDefinitionVO toDefinitionVO(WfDefinitionDO definition, List<WfNodeDO> nodes) {
        return new FlowDefinitionVO(definition.getId(), definition.getBizType(), definition.getName(),
                definition.getStatus(), definition.getRemark(),
                nodes.stream().map(node -> new FlowNodeVO(node.getId(), node.getSeqNo(), node.getName(),
                        node.getApproveMode(), node.getApproverType(), node.getApproverValue(),
                        Integer.valueOf(1).equals(node.getAllowSelfApprove()))).toList(),
                definition.getCreateTime());
    }

    private FlowInstanceVO toInstanceVO(WfInstanceDO instance, boolean withHistory) {
        List<FlowTaskVO> history = withHistory
                ? taskMapper.selectList(new LambdaQueryWrapper<WfTaskDO>()
                        .eq(WfTaskDO::getInstanceId, instance.getId())
                        .orderByAsc(WfTaskDO::getSeqNo)
                        .orderByAsc(WfTaskDO::getCreateTime))
                        .stream().map(this::toTaskVO).toList()
                : List.of();
        return new FlowInstanceVO(instance.getId(), instance.getBizType(), instance.getBizId(),
                instance.getTitle(), instance.getHospitalId(), instance.getDeptId(), instance.getStatus(),
                instance.getCurrentSeq(),
                instance.getInitiatorId(), instance.getInitiatorName(), instance.getSubmitTime(),
                instance.getEndTime(), instance.getRemark(), history);
    }

    private FlowTaskVO toTaskVO(WfTaskDO task) {
        WfInstanceDO instance = instanceMapper.selectById(task.getInstanceId());
        return new FlowTaskVO(task.getId(), task.getInstanceId(),
                instance == null ? null : instance.getBizType(),
                instance == null ? null : instance.getBizId(),
                instance == null ? task.getNodeName() : instance.getTitle(),
                task.getHospitalId(), task.getDeptId(), task.getSeqNo(), task.getNodeName(), task.getStatus(),
                instance == null ? null : instance.getInitiatorName(), task.getApproverName(),
                task.getCommentText(), task.getCreateTime(), task.getHandleTime());
    }

    private String currentUsername() {
        return currentUserService.requireCurrentUser().getUsername();
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= 500) {
            return value;
        }
        return value.substring(0, 500);
    }
}
