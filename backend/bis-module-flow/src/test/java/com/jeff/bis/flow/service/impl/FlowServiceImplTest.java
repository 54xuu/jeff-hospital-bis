package com.jeff.bis.flow.service.impl;

import com.jeff.bis.flow.entity.WfDefinitionDO;
import com.jeff.bis.flow.entity.WfInstanceDO;
import com.jeff.bis.flow.entity.WfNodeDO;
import com.jeff.bis.flow.entity.WfTaskDO;
import com.jeff.bis.flow.mapper.WfDefinitionMapper;
import com.jeff.bis.flow.mapper.WfInstanceMapper;
import com.jeff.bis.flow.mapper.WfNodeMapper;
import com.jeff.bis.flow.mapper.WfTaskMapper;
import com.jeff.bis.flow.spi.FlowBizHandler;
import com.jeff.bis.flow.vo.FlowSubmitRequest;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.security.LoginUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工作流状态机单元测试：未接入业务拒绝提交、提交生成任务、非审核人不能审、撤回仅限发起人。
 */
@ExtendWith(MockitoExtension.class)
class FlowServiceImplTest {

    private static final String BIZ_TYPE = "demo_business";
    private static final String BIZ_ID = "1001";
    private static final Long INITIATOR = 1L;
    private static final Long APPROVER = 2L;
    private static final Long HOSPITAL = 10L;
    private static final Long DEPT_ER = 30L;

    @Mock
    private WfDefinitionMapper definitionMapper;
    @Mock
    private WfNodeMapper nodeMapper;
    @Mock
    private WfInstanceMapper instanceMapper;
    @Mock
    private WfTaskMapper taskMapper;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private SysRoleMapper roleMapper;
    @Mock
    private SysUserRoleMapper userRoleMapper;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private FlowBizHandler handler;

    private FlowServiceImpl service;

    @BeforeEach
    void setUp() {
        // 构造时按 bizType 建索引，必须先打桩
        lenient().when(handler.bizType()).thenReturn(BIZ_TYPE);
        lenient().when(handler.hospitalId(BIZ_ID)).thenReturn(HOSPITAL);
        service = new FlowServiceImpl(definitionMapper, nodeMapper, instanceMapper, taskMapper,
                currentUserService, roleMapper, userRoleMapper, userMapper, List.of(handler));
        lenient().when(currentUserService.requireCurrentUser())
                .thenReturn(loginUser(INITIATOR, "initiator"));
        lenient().when(currentUserService.currentDeptId()).thenReturn(DEPT_ER);
    }

    @Test
    void submitRejectsUnknownBizType() {
        service = new FlowServiceImpl(definitionMapper, nodeMapper, instanceMapper, taskMapper,
                currentUserService, roleMapper, userRoleMapper, userMapper, List.of());

        assertThatThrownBy(() -> service.submit(new FlowSubmitRequest("unknown", BIZ_ID, null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("未接入审核流程");
    }

    @Test
    void submitRequiresEnabledDefinition() {
        when(definitionMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> service.submit(new FlowSubmitRequest(BIZ_TYPE, BIZ_ID, null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("未配置启用的审核流程");
    }

    @Test
    void submitCreatesInstanceAndFirstNodeTask() {
        when(definitionMapper.selectOne(any())).thenReturn(definition());
        when(instanceMapper.selectOne(any())).thenReturn(null);
        when(nodeMapper.selectList(any())).thenReturn(List.of(node(1, "ANY", "USER", String.valueOf(APPROVER))));
        when(handler.title(BIZ_ID)).thenReturn("检验报告 1001");
        when(instanceMapper.insert(any(WfInstanceDO.class))).thenAnswer(invocation -> {
            WfInstanceDO instance = invocation.getArgument(0);
            instance.setId(500L);
            return 1;
        });

        service.submit(new FlowSubmitRequest(BIZ_TYPE, BIZ_ID, "提交审核"));

        verify(handler).validateSubmit(BIZ_ID, HOSPITAL);
        ArgumentCaptor<WfInstanceDO> instance = ArgumentCaptor.forClass(WfInstanceDO.class);
        verify(instanceMapper).insert(instance.capture());
        assertThat(instance.getValue().getDeptId()).isEqualTo(DEPT_ER);
        ArgumentCaptor<WfTaskDO> task = ArgumentCaptor.forClass(WfTaskDO.class);
        verify(taskMapper).insert(task.capture());
        assertThat(task.getValue().getApproverUserId()).isEqualTo(APPROVER);
        assertThat(task.getValue().getStatus()).isEqualTo("PENDING");
        assertThat(task.getValue().getHospitalId()).isEqualTo(HOSPITAL);
        assertThat(task.getValue().getDeptId()).isEqualTo(DEPT_ER);
    }

    @Test
    void submitWithoutStaffProfileLeavesDeptEmpty() {
        lenient().when(currentUserService.currentDeptId()).thenReturn(null);
        when(definitionMapper.selectOne(any())).thenReturn(definition());
        when(instanceMapper.selectOne(any())).thenReturn(null);
        when(nodeMapper.selectList(any())).thenReturn(List.of(node(1, "ANY", "USER", String.valueOf(APPROVER))));
        when(handler.title(BIZ_ID)).thenReturn("检验报告 1001");
        when(instanceMapper.insert(any(WfInstanceDO.class))).thenAnswer(invocation -> {
            WfInstanceDO inserted = invocation.getArgument(0);
            inserted.setId(500L);
            return 1;
        });

        service.submit(new FlowSubmitRequest(BIZ_TYPE, BIZ_ID, null));

        ArgumentCaptor<WfInstanceDO> instance = ArgumentCaptor.forClass(WfInstanceDO.class);
        verify(instanceMapper).insert(instance.capture());
        assertThat(instance.getValue().getDeptId()).isNull();
        ArgumentCaptor<WfTaskDO> task = ArgumentCaptor.forClass(WfTaskDO.class);
        verify(taskMapper).insert(task.capture());
        assertThat(task.getValue().getDeptId()).isNull();
    }

    @Test
    void initiatorCannotApproveOwnBill() {
        // 节点只配置了发起人自己，且不允许自审：没有可用审核人
        when(definitionMapper.selectOne(any())).thenReturn(definition());
        when(instanceMapper.selectOne(any())).thenReturn(null);
        when(nodeMapper.selectList(any())).thenReturn(List.of(node(1, "ANY", "USER", String.valueOf(INITIATOR))));

        assertThatThrownBy(() -> service.submit(new FlowSubmitRequest(BIZ_TYPE, BIZ_ID, null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("没有可用的审核人");
        verify(taskMapper, never()).insert(any(WfTaskDO.class));
    }

    @Test
    void approvingSomeoneElsesTaskIsForbidden() {
        WfTaskDO task = new WfTaskDO();
        task.setId(700L);
        task.setInstanceId(500L);
        task.setApproverUserId(APPROVER);
        task.setStatus("PENDING");
        when(taskMapper.selectById(700L)).thenReturn(task);

        assertThatThrownBy(() -> service.approve(700L, "同意"))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
    }

    @Test
    void onlyInitiatorCanWithdraw() {
        WfInstanceDO instance = new WfInstanceDO();
        instance.setId(500L);
        instance.setStatus("RUNNING");
        instance.setInitiatorId(APPROVER);
        when(instanceMapper.selectById(500L)).thenReturn(instance);

        assertThatThrownBy(() -> service.withdraw(500L))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
    }

    @Test
    void finishedInstanceCannotBeWithdrawn() {
        WfInstanceDO instance = new WfInstanceDO();
        instance.setId(500L);
        instance.setStatus("APPROVED");
        instance.setInitiatorId(INITIATOR);
        when(instanceMapper.selectById(500L)).thenReturn(instance);

        assertThatThrownBy(() -> service.withdraw(500L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("只有审核中的流程可以撤回");
    }

    private static WfDefinitionDO definition() {
        WfDefinitionDO definition = new WfDefinitionDO();
        definition.setId(400L);
        definition.setBizType(BIZ_TYPE);
        definition.setStatus(1);
        return definition;
    }

    private static WfNodeDO node(int seqNo, String mode, String approverType, String approverValue) {
        WfNodeDO node = new WfNodeDO();
        node.setId(600L + seqNo);
        node.setDefinitionId(400L);
        node.setSeqNo(seqNo);
        node.setName("第 " + seqNo + " 级审核");
        node.setApproveMode(mode);
        node.setApproverType(approverType);
        node.setApproverValue(approverValue);
        node.setAllowSelfApprove(0);
        return node;
    }

    private static LoginUser loginUser(Long userId, String username) {
        return new LoginUser(userId, username, username, List.of("nurse"), List.of(), List.of(),
                List.of(HOSPITAL), HOSPITAL);
    }
}
