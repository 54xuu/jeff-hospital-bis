package com.jeff.bis.dept.service.impl;

import com.jeff.bis.dept.entity.DeptDO;
import com.jeff.bis.dept.mapper.DeptMapper;
import com.jeff.bis.dept.vo.DeptSaveRequest;
import com.jeff.bis.dept.vo.DeptTreeQuery;
import com.jeff.bis.dept.vo.DeptVO;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.vo.HospitalBrief;
import com.jeff.bis.system.security.LoginUser;
import com.jeff.bis.system.service.impl.UserHospitalServiceImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 科室管理单元测试：上级科室防环、树形装配与医院数据范围隔离。
 */
@ExtendWith(MockitoExtension.class)
class DeptServiceImplTest {

    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;
    private static final Long ROOT_ID = 100L;
    private static final Long CHILD_ID = 200L;
    private static final Long GRANDCHILD_ID = 300L;

    @Mock
    private DeptMapper deptMapper;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private ObjectProvider<HospitalInfoProvider> hospitalInfoProvider;

    @Mock
    private HospitalInfoProvider hospitalInfo;

    private DeptServiceImpl deptService;

    @BeforeEach
    void setUp() {
        lenient().when(hospitalInfoProvider.getIfAvailable()).thenReturn(hospitalInfo);
        // 默认所有医院都存在且启用
        lenient().when(hospitalInfo.findByIds(any())).thenAnswer(invocation -> {
            java.util.Collection<Long> ids = invocation.getArgument(0);
            return ids.stream().map(id -> new HospitalBrief(id, "H" + id, "医院" + id, 1)).toList();
        });
        deptService = new DeptServiceImpl(deptMapper, currentUserService,
                new UserHospitalServiceImpl(currentUserService, hospitalInfoProvider));
    }

    @Test
    void treeNestsChildrenUnderParents() {
        loginAs(List.of("dept:list"), List.of(HOSPITAL_A));
        when(deptMapper.selectList(any())).thenReturn(List.of(
                dept(ROOT_ID, HOSPITAL_A, null),
                dept(CHILD_ID, HOSPITAL_A, ROOT_ID),
                dept(GRANDCHILD_ID, HOSPITAL_A, CHILD_ID)));

        List<DeptVO> tree = deptService.tree(new DeptTreeQuery());

        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).getId()).isEqualTo(ROOT_ID);
        assertThat(tree.get(0).getChildren()).hasSize(1);
        assertThat(tree.get(0).getChildren().get(0).getId()).isEqualTo(CHILD_ID);
        assertThat(tree.get(0).getChildren().get(0).getChildren().get(0).getId()).isEqualTo(GRANDCHILD_ID);
    }

    @Test
    void nodeWithMissingParentBecomesRoot() {
        loginAs(List.of("dept:list"), List.of(HOSPITAL_A));
        when(deptMapper.selectList(any())).thenReturn(List.of(dept(CHILD_ID, HOSPITAL_A, ROOT_ID)));

        List<DeptVO> tree = deptService.tree(new DeptTreeQuery());

        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).getId()).isEqualTo(CHILD_ID);
        assertThat(tree.get(0).getChildren()).isEmpty();
    }

    @Test
    void treeOfForeignHospitalIsForbidden() {
        loginAs(List.of("dept:list"), List.of(HOSPITAL_A));
        DeptTreeQuery query = new DeptTreeQuery();
        query.setHospitalId(HOSPITAL_B);

        assertThatThrownBy(() -> deptService.tree(query))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(deptMapper, never()).selectList(any());
    }

    @Test
    void parentCannotBeSelf() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));
        when(deptMapper.selectById(CHILD_ID)).thenReturn(dept(CHILD_ID, HOSPITAL_A, ROOT_ID));

        assertThatThrownBy(() -> deptService.update(CHILD_ID, saveRequest(HOSPITAL_A, CHILD_ID)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("上级科室不能设置为自身");
        verify(deptMapper, never()).update(any(), any());
    }

    @Test
    void parentCannotBeOwnDescendant() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));
        when(deptMapper.selectById(ROOT_ID)).thenReturn(dept(ROOT_ID, HOSPITAL_A, null));
        when(deptMapper.selectById(CHILD_ID)).thenReturn(dept(CHILD_ID, HOSPITAL_A, ROOT_ID));

        assertThatThrownBy(() -> deptService.update(ROOT_ID, saveRequest(HOSPITAL_A, CHILD_ID)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("上级科室不能设置为自身的下级科室");
        verify(deptMapper, never()).update(any(), any());
    }

    @Test
    void parentCannotBeDeepDescendant() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));
        when(deptMapper.selectById(ROOT_ID)).thenReturn(dept(ROOT_ID, HOSPITAL_A, null));
        when(deptMapper.selectById(GRANDCHILD_ID)).thenReturn(dept(GRANDCHILD_ID, HOSPITAL_A, CHILD_ID));
        when(deptMapper.selectById(CHILD_ID)).thenReturn(dept(CHILD_ID, HOSPITAL_A, ROOT_ID));

        assertThatThrownBy(() -> deptService.update(ROOT_ID, saveRequest(HOSPITAL_A, GRANDCHILD_ID)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("上级科室不能设置为自身的下级科室");
    }

    @Test
    void parentMustBelongToSameHospital() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));
        when(deptMapper.selectById(CHILD_ID)).thenReturn(dept(CHILD_ID, HOSPITAL_A, null));
        when(deptMapper.selectById(ROOT_ID)).thenReturn(dept(ROOT_ID, HOSPITAL_B, null));

        assertThatThrownBy(() -> deptService.update(CHILD_ID, saveRequest(HOSPITAL_A, ROOT_ID)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("上级科室不属于同一医院");
    }

    @Test
    void parentMustExist() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));
        when(deptMapper.selectById(CHILD_ID)).thenReturn(dept(CHILD_ID, HOSPITAL_A, null));
        when(deptMapper.selectById(ROOT_ID)).thenReturn(null);

        assertThatThrownBy(() -> deptService.update(CHILD_ID, saveRequest(HOSPITAL_A, ROOT_ID)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.NOT_FOUND.getHttpStatus()));
    }

    @Test
    void duplicateCodeInSameHospitalIsRejected() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));
        when(deptMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> deptService.create(saveRequest(HOSPITAL_A, null)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    assertThat(((BizException) ex).getHttpStatus()).isEqualTo(ErrorCode.CONFLICT.getHttpStatus());
                    assertThat(ex.getMessage()).contains("科室编码已存在");
                });
        verify(deptMapper, never()).insert(any(DeptDO.class));
    }

    @Test
    void creatingInForeignHospitalIsForbidden() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));

        assertThatThrownBy(() -> deptService.create(saveRequest(HOSPITAL_B, null)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(deptMapper, never()).insert(any(DeptDO.class));
    }

    @Test
    void deletingForeignDeptIsForbidden() {
        loginAs(List.of("dept:delete"), List.of(HOSPITAL_A));
        when(deptMapper.selectById(CHILD_ID)).thenReturn(dept(CHILD_ID, HOSPITAL_B, null));

        assertThatThrownBy(() -> deptService.delete(CHILD_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.FORBIDDEN.getHttpStatus()));
        verify(deptMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void creatingInDisabledHospitalIsRejected() {
        loginAs(List.of("dept:save"), List.of(HOSPITAL_A));
        doReturn(List.of(new HospitalBrief(HOSPITAL_A, "H", "医院A", 0))).when(hospitalInfo).findByIds(any());

        assertThatThrownBy(() -> deptService.create(saveRequest(HOSPITAL_A, null)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    assertThat(((BizException) ex).getHttpStatus()).isEqualTo(ErrorCode.CONFLICT.getHttpStatus());
                    assertThat(ex.getMessage()).contains("医院已停用");
                });
        verify(deptMapper, never()).insert(any(DeptDO.class));
    }

    @Test
    void creatingInDeletedHospitalIsRejected() {
        loginAs(List.of("*:*:*"), List.of());
        doReturn(List.of()).when(hospitalInfo).findByIds(any());

        assertThatThrownBy(() -> deptService.create(saveRequest(HOSPITAL_B, null)))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.NOT_FOUND.getHttpStatus()));
        verify(deptMapper, never()).insert(any(DeptDO.class));
    }

    @Test
    void readingDisabledHospitalIsAllowed() {
        loginAs(List.of("dept:list"), List.of(HOSPITAL_A));
        doReturn(List.of(new HospitalBrief(HOSPITAL_A, "H", "医院A", 0))).when(hospitalInfo).findByIds(any());
        DeptTreeQuery query = new DeptTreeQuery();
        query.setHospitalId(HOSPITAL_A);
        when(deptMapper.selectList(any())).thenReturn(List.of());

        assertThat(deptService.tree(query)).isEmpty();
    }

    private void loginAs(List<String> permissions, List<Long> hospitalIds) {
        lenient().when(currentUserService.isSuperAdmin()).thenReturn(permissions.contains("*:*:*"));
        lenient().when(currentUserService.requireCurrentUser()).thenReturn(new LoginUser(1L, "tester", "测试员",
                List.of("nurse"), permissions, permissions, hospitalIds,
                hospitalIds.isEmpty() ? null : hospitalIds.get(0)));
    }

    private static DeptDO dept(Long id, Long hospitalId, Long parentId) {
        DeptDO dept = new DeptDO();
        dept.setId(id);
        dept.setHospitalId(hospitalId);
        dept.setCode("D" + id);
        dept.setName("科室" + id);
        dept.setParentId(parentId);
        dept.setSortOrder(0);
        dept.setStatus(1);
        dept.setDeleted(0);
        return dept;
    }

    private static DeptSaveRequest saveRequest(Long hospitalId, Long parentId) {
        return new DeptSaveRequest(hospitalId, "D001", "测试科室", "clinical", parentId, "张三", 1, 1, null);
    }
}
