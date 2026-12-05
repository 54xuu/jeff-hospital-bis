package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysDictDataDO;
import com.jeff.bis.system.entity.SysDictTypeDO;
import com.jeff.bis.system.mapper.SysDictDataMapper;
import com.jeff.bis.system.mapper.SysDictTypeMapper;
import com.jeff.bis.system.vo.DictDataSaveRequest;
import com.jeff.bis.system.vo.DictDataVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据字典单元测试：启用项缓存、变更后失效、停用项不出现在业务下拉。
 */
@ExtendWith(MockitoExtension.class)
class SysDictServiceImplTest {

    private static final String TYPE = "gender";

    @Mock
    private SysDictTypeMapper typeMapper;
    @Mock
    private SysDictDataMapper dataMapper;

    private SysDictServiceImpl service;

    @BeforeEach
    void setUp() {
        // Lambda 条件需要实体表信息缓存，纯单元测试下手动初始化
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SysDictDataDO.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SysDictTypeDO.class);
        service = new SysDictServiceImpl(typeMapper, dataMapper);
    }

    @Test
    void enabledDataIsCached() {
        when(dataMapper.selectList(any())).thenReturn(List.of(data("male", "男", 1), data("female", "女", 1)));

        service.listEnabledData(TYPE);
        service.listEnabledData(TYPE);
        service.listEnabledData(TYPE);

        // 三次取用只查一次库
        verify(dataMapper, times(1)).selectList(any());
    }

    @Test
    void disabledItemsAreExcluded() {
        when(dataMapper.selectList(any())).thenReturn(List.of(data("male", "男", 1), data("old", "停用项", 0)));

        List<DictDataVO> items = service.listEnabledData(TYPE);

        assertThat(items).extracting(DictDataVO::value).containsExactly("male");
    }

    @Test
    void creatingDataInvalidatesCache() {
        when(dataMapper.selectList(any())).thenReturn(List.of(data("male", "男", 1)));
        when(typeMapper.selectOne(any())).thenReturn(type());
        when(dataMapper.selectCount(any())).thenReturn(0L);
        service.listEnabledData(TYPE);

        service.createData(new DictDataSaveRequest(null, TYPE, "female", "女", 2, 1, null));
        service.listEnabledData(TYPE);

        verify(dataMapper, times(2)).selectList(any());
    }

    @Test
    void updatingDataInvalidatesCache() {
        SysDictDataDO existing = data("male", "男", 1);
        existing.setId(1L);
        when(dataMapper.selectList(any())).thenReturn(List.of(existing));
        when(dataMapper.selectById(1L)).thenReturn(existing);
        service.listEnabledData(TYPE);

        service.updateData(1L, new DictDataSaveRequest(1L, TYPE, "male", "男性", 1, 1, null));
        service.listEnabledData(TYPE);

        verify(dataMapper, times(2)).selectList(any());
    }

    @Test
    void deletingTypeAlsoDeletesItsData() {
        SysDictTypeDO existing = type();
        existing.setId(9L);
        when(typeMapper.selectById(9L)).thenReturn(existing);

        service.deleteType(9L);

        verify(dataMapper).delete(any());
        verify(typeMapper).deleteById(9L);
    }

    @Test
    void typeCodeCannotBeChanged() {
        SysDictTypeDO existing = type();
        existing.setId(9L);
        when(typeMapper.selectById(9L)).thenReturn(existing);

        assertThatThrownBy(() -> service.updateType(9L,
                new com.jeff.bis.system.vo.DictTypeSaveRequest(9L, "other", "其他", 1, null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不可修改")
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.CONFLICT.getHttpStatus()));
    }

    @Test
    void dataValueCannotBeChanged() {
        SysDictDataDO existing = data("male", "男", 1);
        existing.setId(1L);
        when(dataMapper.selectById(1L)).thenReturn(existing);

        assertThatThrownBy(() -> service.updateData(1L,
                new DictDataSaveRequest(1L, TYPE, "female", "女", 1, 1, null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不可修改");
    }

    private static SysDictTypeDO type() {
        SysDictTypeDO entity = new SysDictTypeDO();
        entity.setCode(TYPE);
        entity.setName("性别");
        entity.setStatus(1);
        return entity;
    }

    private static SysDictDataDO data(String value, String label, int status) {
        SysDictDataDO entity = new SysDictDataDO();
        entity.setTypeCode(TYPE);
        entity.setValue(value);
        entity.setLabel(label);
        entity.setSortOrder(0);
        entity.setStatus(status);
        return entity;
    }
}
