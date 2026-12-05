package com.jeff.bis.hospital.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.hospital.entity.HospitalDO;
import com.jeff.bis.hospital.mapper.HospitalMapper;
import com.jeff.bis.hospital.service.HospitalService;
import com.jeff.bis.hospital.vo.HospitalPageQuery;
import com.jeff.bis.hospital.vo.HospitalSaveRequest;
import com.jeff.bis.hospital.vo.HospitalVO;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.UserHospitalService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 医院管理实现。
 *
 * <p>医院数据范围：列表与下拉按当前用户授权医院过滤；按 ID 的编辑、启停与删除先校验医院访问权；
 * 新增医院属于顶层维度操作，仅超级管理员可执行。
 */
@Service
public class HospitalServiceImpl implements HospitalService {

    private static final int STATUS_ENABLED = 1;

    private final HospitalMapper hospitalMapper;
    private final CurrentUserService currentUserService;
    private final UserHospitalService userHospitalService;

    public HospitalServiceImpl(HospitalMapper hospitalMapper,
                               CurrentUserService currentUserService,
                               UserHospitalService userHospitalService) {
        this.hospitalMapper = hospitalMapper;
        this.currentUserService = currentUserService;
        this.userHospitalService = userHospitalService;
    }

    @Override
    public PageResult<HospitalVO> page(HospitalPageQuery query) {
        LambdaQueryWrapper<HospitalDO> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(condition -> condition
                    .like(HospitalDO::getCode, keyword)
                    .or().like(HospitalDO::getName, keyword));
        }
        if (query.getStatus() != null) {
            wrapper.eq(HospitalDO::getStatus, query.getStatus());
        }
        List<Long> scopeHospitalIds = scopeHospitalIds();
        if (scopeHospitalIds != null) {
            if (scopeHospitalIds.isEmpty()) {
                return PageResult.of(List.of(), 0);
            }
            wrapper.in(HospitalDO::getId, scopeHospitalIds);
        }
        wrapper.orderByAsc(HospitalDO::getSortOrder).orderByAsc(HospitalDO::getId);
        IPage<HospitalDO> page = hospitalMapper.selectPage(query.toPage(), wrapper);
        return PageResult.of(page.getRecords().stream().map(HospitalServiceImpl::toVO).toList(), page.getTotal());
    }

    @Override
    public List<HospitalVO> listEnabled() {
        LambdaQueryWrapper<HospitalDO> wrapper = new LambdaQueryWrapper<HospitalDO>()
                .eq(HospitalDO::getStatus, STATUS_ENABLED);
        List<Long> scopeHospitalIds = scopeHospitalIds();
        if (scopeHospitalIds != null) {
            if (scopeHospitalIds.isEmpty()) {
                return List.of();
            }
            wrapper.in(HospitalDO::getId, scopeHospitalIds);
        }
        wrapper.orderByAsc(HospitalDO::getSortOrder).orderByAsc(HospitalDO::getId);
        return hospitalMapper.selectList(wrapper).stream().map(HospitalServiceImpl::toVO).toList();
    }

    @Override
    @Transactional
    public HospitalVO create(HospitalSaveRequest request) {
        if (!userHospitalService.isSuperAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅超级管理员可新增医院");
        }
        String code = request.code().trim();
        ensureCodeAvailable(code, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        HospitalDO entity = new HospitalDO();
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setLevel(trimToNull(request.level()));
        entity.setNature(trimToNull(request.nature()));
        entity.setAddress(trimToNull(request.address()));
        entity.setPhone(trimToNull(request.phone()));
        entity.setBedCount(request.bedCount());
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        insert(entity);
        return toVO(entity);
    }

    @Override
    @Transactional
    public HospitalVO update(Long id, HospitalSaveRequest request) {
        HospitalDO existing = requireHospital(id);
        userHospitalService.assertHospitalAccess(id);
        String code = request.code().trim();
        ensureCodeAvailable(code, id);
        hospitalMapper.update(null, new LambdaUpdateWrapper<HospitalDO>()
                .eq(HospitalDO::getId, id)
                .set(HospitalDO::getCode, code)
                .set(HospitalDO::getName, request.name().trim())
                .set(HospitalDO::getLevel, trimToNull(request.level()))
                .set(HospitalDO::getNature, trimToNull(request.nature()))
                .set(HospitalDO::getAddress, trimToNull(request.address()))
                .set(HospitalDO::getPhone, trimToNull(request.phone()))
                .set(HospitalDO::getBedCount, request.bedCount())
                .set(HospitalDO::getSortOrder, request.sortOrder() == null ? existing.getSortOrder() : request.sortOrder())
                .set(HospitalDO::getStatus, request.status() == null ? existing.getStatus() : request.status())
                .set(HospitalDO::getRemark, trimToNull(request.remark()))
                .set(HospitalDO::getUpdateBy, currentUsername())
                .set(HospitalDO::getUpdateTime, LocalDateTime.now()));
        return toVO(requireHospital(id));
    }

    @Override
    @Transactional
    public void updateStatus(Long id, Integer status) {
        requireHospital(id);
        userHospitalService.assertHospitalAccess(id);
        hospitalMapper.update(null, new LambdaUpdateWrapper<HospitalDO>()
                .eq(HospitalDO::getId, id)
                .set(HospitalDO::getStatus, status)
                .set(HospitalDO::getUpdateBy, currentUsername())
                .set(HospitalDO::getUpdateTime, LocalDateTime.now()));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        requireHospital(id);
        userHospitalService.assertHospitalAccess(id);
        hospitalMapper.deleteById(id);
    }

    /**
     * 查询范围：超级管理员不限（返回 {@code null}），其余用户限制在授权医院内。
     */
    private List<Long> scopeHospitalIds() {
        if (userHospitalService.isSuperAdmin()) {
            return null;
        }
        return userHospitalService.currentAuthorizedHospitalIds();
    }

    private HospitalDO requireHospital(Long id) {
        HospitalDO hospital = hospitalMapper.selectById(id);
        if (hospital == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "医院不存在");
        }
        return hospital;
    }

    private void ensureCodeAvailable(String code, Long excludeId) {
        LambdaQueryWrapper<HospitalDO> wrapper = new LambdaQueryWrapper<HospitalDO>()
                .eq(HospitalDO::getCode, code);
        if (excludeId != null) {
            wrapper.ne(HospitalDO::getId, excludeId);
        }
        if (hospitalMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "医院编码已存在：" + code);
        }
    }

    /**
     * 唯一索引兜底：并发写入撞唯一约束时同样返回明确中文错误，而不是 500。
     * 达梦驱动把唯一冲突翻译成 {@link DataIntegrityViolationException}（{@code DuplicateKeyException} 的父类）。
     */
    private void insert(HospitalDO entity) {
        try {
            hospitalMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "医院编码已存在：" + entity.getCode());
        }
    }

    private static HospitalVO toVO(HospitalDO entity) {
        return new HospitalVO(entity.getId(), entity.getCode(), entity.getName(), entity.getLevel(),
                entity.getNature(), entity.getAddress(), entity.getPhone(), entity.getBedCount(),
                entity.getSortOrder(), entity.getStatus(), entity.getRemark(), entity.getCreateTime());
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private String currentUsername() {
        return currentUserService.requireCurrentUser().getUsername();
    }
}
