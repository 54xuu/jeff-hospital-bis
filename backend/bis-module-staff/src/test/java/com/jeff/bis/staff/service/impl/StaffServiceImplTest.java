package com.jeff.bis.staff.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.staff.entity.StaffDO;
import com.jeff.bis.staff.mapper.StaffMapper;
import com.jeff.bis.staff.vo.StaffSaveRequest;
import com.jeff.bis.staff.vo.StaffVO;
import com.jeff.bis.system.service.UserHospitalService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 员工档案单元测试：拼音码生成、工号唯一、医院不可变更与启停。
 */
@ExtendWith(MockitoExtension.class)
class StaffServiceImplTest {

    private static final Long HOSPITAL_A = 10L;
    private static final Long HOSPITAL_B = 20L;
    private static final Long STAFF_ID = 100L;

    @Mock
    private StaffMapper staffMapper;
    @Mock
    private UserHospitalService userHospitalService;

    private StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        // Lambda 更新条件需要实体表信息缓存，纯单元测试下手动初始化
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), StaffDO.class);
        service = new StaffServiceImpl(staffMapper, userHospitalService);
    }

    @Test
    void createGeneratesPinyinCode() {
        when(staffMapper.selectCount(any())).thenReturn(0L);
        when(staffMapper.insert(any(StaffDO.class))).thenAnswer(invocation -> {
            StaffDO entity = invocation.getArgument(0);
            entity.setId(STAFF_ID);
            return 1;
        });

        StaffVO created = service.create(request(HOSPITAL_A, "S001", "张三"));

        assertThat(created.pinyinCode()).isEqualTo("ZS");
        assertThat(created.staffNo()).isEqualTo("S001");
        verify(userHospitalService).requireActiveHospital(HOSPITAL_A);
    }

    @Test
    void duplicateStaffNoInSameHospitalIsRejected() {
        when(staffMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.create(request(HOSPITAL_A, "S001", "张三")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("工号已存在")
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.CONFLICT.getHttpStatus()));
        verify(staffMapper, never()).insert(any(StaffDO.class));
    }

    @Test
    void hospitalCannotBeChangedOnUpdate() {
        when(staffMapper.selectById(STAFF_ID)).thenReturn(staff(HOSPITAL_A));

        assertThatThrownBy(() -> service.update(STAFF_ID, request(HOSPITAL_B, "S001", "张三")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不可修改");
    }

    @Test
    void updateStatusWritesStatus() {
        when(staffMapper.selectById(STAFF_ID)).thenReturn(staff(HOSPITAL_A));

        service.updateStatus(STAFF_ID, 0);

        verify(staffMapper).update(any(), any());
        verify(userHospitalService).requireActiveHospital(HOSPITAL_A);
    }

    @Test
    void optionsListsOnlyEnabledStaff() {
        when(staffMapper.selectList(any())).thenReturn(java.util.List.of(staff(HOSPITAL_A)));

        service.options(HOSPITAL_A);

        verify(userHospitalService).assertHospitalAccess(HOSPITAL_A);
        verify(staffMapper).selectList(any());
    }

    private static StaffDO staff(Long hospitalId) {
        StaffDO entity = new StaffDO();
        entity.setId(STAFF_ID);
        entity.setHospitalId(hospitalId);
        entity.setStaffNo("S001");
        entity.setName("张三");
        entity.setStatus(1);
        return entity;
    }

    private static StaffSaveRequest request(Long hospitalId, String staffNo, String name) {
        return new StaffSaveRequest(null, hospitalId, staffNo, name, "male", null, "主治医师",
                "医师", "医生", null, "13800001111", 1, null);
    }
}
