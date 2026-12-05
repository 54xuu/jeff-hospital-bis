package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.entity.SysDictDataDO;
import com.jeff.bis.system.entity.SysDictTypeDO;
import com.jeff.bis.system.mapper.SysDictDataMapper;
import com.jeff.bis.system.mapper.SysDictTypeMapper;
import com.jeff.bis.system.service.SysDictService;
import com.jeff.bis.system.vo.DictDataSaveRequest;
import com.jeff.bis.system.vo.DictDataVO;
import com.jeff.bis.system.vo.DictTypeSaveRequest;
import com.jeff.bis.system.vo.DictTypeVO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 数据字典实现。
 *
 * <p>业务下拉走 {@link #listEnabledData(String)}，结果按类型做进程内缓存（10 分钟）；字典的增删改在事务提交后失效缓存。
 * 字典是全系统共享的基础数据，不做医院维度过滤。
 */
@Service
public class SysDictServiceImpl implements SysDictService {

    private static final int STATUS_ENABLED = 1;

    private final SysDictTypeMapper typeMapper;
    private final SysDictDataMapper dataMapper;
    private final Cache<String, List<DictDataVO>> enabledCache = Caffeine.newBuilder()
            .maximumSize(500)
            .expireAfterWrite(Duration.ofMinutes(10))
            .build();

    public SysDictServiceImpl(SysDictTypeMapper typeMapper, SysDictDataMapper dataMapper) {
        this.typeMapper = typeMapper;
        this.dataMapper = dataMapper;
    }

    @Override
    public List<DictTypeVO> listTypes(String keyword) {
        LambdaQueryWrapper<SysDictTypeDO> wrapper = new LambdaQueryWrapper<SysDictTypeDO>()
                .orderByAsc(SysDictTypeDO::getCode);
        if (StringUtils.hasText(keyword)) {
            String value = keyword.trim();
            wrapper.and(condition -> condition.like(SysDictTypeDO::getCode, value)
                    .or().like(SysDictTypeDO::getName, value));
        }
        return typeMapper.selectList(wrapper).stream().map(SysDictServiceImpl::toTypeVO).toList();
    }

    @Override
    @BisAudit(action = "dict:type-create", targetType = "dict_type")
    @Transactional
    public DictTypeVO createType(DictTypeSaveRequest request) {
        String code = request.code().trim();
        ensureTypeCodeAvailable(code, null);
        SysDictTypeDO entity = new SysDictTypeDO();
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy("dict");
        entity.setCreateTime(LocalDateTime.now());
        insertType(entity);
        return toTypeVO(entity);
    }

    @Override
    @BisAudit(action = "dict:type-update", targetType = "dict_type", targetId = "#id")
    @Transactional
    public DictTypeVO updateType(Long id, DictTypeSaveRequest request) {
        SysDictTypeDO existing = requireType(id);
        if (!existing.getCode().equals(request.code().trim())) {
            throw new BizException(ErrorCode.CONFLICT, "字典类型编码创建后不可修改");
        }
        typeMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysDictTypeDO>()
                .eq(SysDictTypeDO::getId, id)
                .set(SysDictTypeDO::getName, request.name().trim())
                .set(SysDictTypeDO::getStatus, request.status() == null ? existing.getStatus() : request.status())
                .set(SysDictTypeDO::getRemark, trimToNull(request.remark()))
                .set(SysDictTypeDO::getUpdateTime, LocalDateTime.now()));
        invalidate(existing.getCode());
        return toTypeVO(requireType(id));
    }

    @Override
    @BisAudit(action = "dict:type-delete", targetType = "dict_type", targetId = "#id")
    @Transactional
    public void deleteType(Long id) {
        SysDictTypeDO existing = requireType(id);
        dataMapper.delete(new LambdaQueryWrapper<SysDictDataDO>().eq(SysDictDataDO::getTypeCode, existing.getCode()));
        typeMapper.deleteById(id);
        invalidate(existing.getCode());
    }

    @Override
    public List<DictDataVO> listData(String typeCode) {
        return dataMapper.selectList(new LambdaQueryWrapper<SysDictDataDO>()
                        .eq(SysDictDataDO::getTypeCode, typeCode)
                        .orderByAsc(SysDictDataDO::getSortOrder)
                        .orderByAsc(SysDictDataDO::getValue))
                .stream().map(SysDictServiceImpl::toDataVO).toList();
    }

    @Override
    public List<DictDataVO> listEnabledData(String typeCode) {
        if (!StringUtils.hasText(typeCode)) {
            return List.of();
        }
        return enabledCache.get(typeCode, code -> listData(code).stream()
                .filter(item -> Integer.valueOf(STATUS_ENABLED).equals(item.status()))
                .toList());
    }

    @Override
    @BisAudit(action = "dict:data-create", targetType = "dict_data")
    @Transactional
    public DictDataVO createData(DictDataSaveRequest request) {
        requireTypeByCode(request.typeCode().trim());
        ensureDataValueAvailable(request.typeCode().trim(), request.value().trim(), null);
        SysDictDataDO entity = new SysDictDataDO();
        entity.setTypeCode(request.typeCode().trim());
        entity.setValue(request.value().trim());
        entity.setLabel(request.label().trim());
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy("dict");
        entity.setCreateTime(LocalDateTime.now());
        insertData(entity);
        invalidate(entity.getTypeCode());
        return toDataVO(entity);
    }

    @Override
    @BisAudit(action = "dict:data-update", targetType = "dict_data", targetId = "#id")
    @Transactional
    public DictDataVO updateData(Long id, DictDataSaveRequest request) {
        SysDictDataDO existing = requireData(id);
        if (!existing.getTypeCode().equals(request.typeCode().trim())
                || !existing.getValue().equals(request.value().trim())) {
            throw new BizException(ErrorCode.CONFLICT, "字典类型与字典值创建后不可修改，请新增一条后停用旧值");
        }
        dataMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysDictDataDO>()
                .eq(SysDictDataDO::getId, id)
                .set(SysDictDataDO::getLabel, request.label().trim())
                .set(SysDictDataDO::getSortOrder, request.sortOrder() == null ? 0 : request.sortOrder())
                .set(SysDictDataDO::getStatus, request.status())
                .set(SysDictDataDO::getRemark, trimToNull(request.remark()))
                .set(SysDictDataDO::getUpdateTime, LocalDateTime.now()));
        invalidate(existing.getTypeCode());
        return toDataVO(requireData(id));
    }

    @Override
    @BisAudit(action = "dict:data-delete", targetType = "dict_data", targetId = "#id")
    @Transactional
    public void deleteData(Long id) {
        SysDictDataDO existing = requireData(id);
        dataMapper.deleteById(id);
        invalidate(existing.getTypeCode());
    }

    private void invalidate(String typeCode) {
        enabledCache.invalidate(typeCode);
    }

    private SysDictTypeDO requireType(Long id) {
        SysDictTypeDO entity = typeMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典类型不存在");
        }
        return entity;
    }

    private SysDictTypeDO requireTypeByCode(String code) {
        SysDictTypeDO entity = typeMapper.selectOne(new LambdaQueryWrapper<SysDictTypeDO>()
                .eq(SysDictTypeDO::getCode, code));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典类型不存在：" + code);
        }
        return entity;
    }

    private SysDictDataDO requireData(Long id) {
        SysDictDataDO entity = dataMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典数据不存在");
        }
        return entity;
    }

    private void ensureTypeCodeAvailable(String code, Long excludeId) {
        LambdaQueryWrapper<SysDictTypeDO> wrapper = new LambdaQueryWrapper<SysDictTypeDO>()
                .eq(SysDictTypeDO::getCode, code);
        if (excludeId != null) {
            wrapper.ne(SysDictTypeDO::getId, excludeId);
        }
        if (typeMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "字典类型编码已存在：" + code);
        }
    }

    private void ensureDataValueAvailable(String typeCode, String value, Long excludeId) {
        LambdaQueryWrapper<SysDictDataDO> wrapper = new LambdaQueryWrapper<SysDictDataDO>()
                .eq(SysDictDataDO::getTypeCode, typeCode)
                .eq(SysDictDataDO::getValue, value);
        if (excludeId != null) {
            wrapper.ne(SysDictDataDO::getId, excludeId);
        }
        if (dataMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该字典类型下已存在字典值：" + value);
        }
    }

    private void insertType(SysDictTypeDO entity) {
        try {
            typeMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "字典类型编码已存在：" + entity.getCode());
        }
    }

    private void insertData(SysDictDataDO entity) {
        try {
            dataMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "该字典类型下已存在字典值：" + entity.getValue());
        }
    }

    private static DictTypeVO toTypeVO(SysDictTypeDO entity) {
        return new DictTypeVO(entity.getId(), entity.getCode(), entity.getName(), entity.getStatus(),
                entity.getRemark(), entity.getCreateTime());
    }

    private static DictDataVO toDataVO(SysDictDataDO entity) {
        return new DictDataVO(entity.getId(), entity.getTypeCode(), entity.getValue(), entity.getLabel(),
                entity.getSortOrder(), entity.getStatus(), entity.getRemark());
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
