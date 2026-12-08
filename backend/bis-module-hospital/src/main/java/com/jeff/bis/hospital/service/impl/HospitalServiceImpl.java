package com.jeff.bis.hospital.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.hospital.entity.HospitalDO;
import com.jeff.bis.hospital.mapper.HospitalMapper;
import com.jeff.bis.hospital.service.HospitalService;
import com.jeff.bis.hospital.storage.HospitalLogoStorage;
import com.jeff.bis.hospital.vo.HospitalPageQuery;
import com.jeff.bis.hospital.vo.HospitalPublicVO;
import com.jeff.bis.hospital.vo.HospitalSaveRequest;
import com.jeff.bis.hospital.vo.HospitalVO;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.UserHospitalService;
import com.jeff.bis.system.spi.HospitalReferenceChecker;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 医院管理实现。
 *
 * <p>医院是全系统顶层维度：新增、编辑、启停、删除仅超级管理员可执行；列表与下拉按当前用户授权医院过滤。
 * 删除前通过 {@link HospitalReferenceChecker} 汇总各业务模块在该医院下的数据，仍有引用时拒绝删除。
 */
@Service
public class HospitalServiceImpl implements HospitalService {

    private static final int STATUS_ENABLED = 1;

    private final HospitalMapper hospitalMapper;
    private final CurrentUserService currentUserService;
    private final UserHospitalService userHospitalService;
    private final ObjectProvider<HospitalReferenceChecker> referenceCheckers;
    private final HospitalLogoStorage logoStorage;

    public HospitalServiceImpl(HospitalMapper hospitalMapper,
                               CurrentUserService currentUserService,
                               UserHospitalService userHospitalService,
                               ObjectProvider<HospitalReferenceChecker> referenceCheckers,
                               HospitalLogoStorage logoStorage) {
        this.hospitalMapper = hospitalMapper;
        this.currentUserService = currentUserService;
        this.userHospitalService = userHospitalService;
        this.referenceCheckers = referenceCheckers;
        this.logoStorage = logoStorage;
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
    @BisAudit(action = "hospital:create", targetType = "hospital")
    @Transactional
    public HospitalVO create(HospitalSaveRequest request) {
        requireSuperAdmin("仅超级管理员可新增医院");
        String code = request.code().trim();
        ensureCodeAvailable(code, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        HospitalDO entity = new HospitalDO();
        entity.setOrgId(request.orgId());
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setLevel(trimToNull(request.level()));
        entity.setNature(trimToNull(request.nature()));
        entity.setAddress(trimToNull(request.address()));
        entity.setPhone(trimToNull(request.phone()));
        entity.setBedCount(request.bedCount());
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setLogoUrl(trimToNull(request.logoUrl()));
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
    @BisAudit(action = "hospital:update", targetType = "hospital", targetId = "#id")
    @Transactional
    public HospitalVO update(Long id, HospitalSaveRequest request) {
        HospitalDO existing = requireHospital(id);
        requireSuperAdmin("仅超级管理员可修改医院");
        String code = request.code().trim();
        ensureCodeAvailable(code, id);
        String logoUrl = trimToNull(request.logoUrl());
        if (logoUrl == null) {
            // 表单清空 Logo 时一并删掉本地上传文件，避免登录页继续显示已删除的图片
            logoStorage.delete(id);
        }
        hospitalMapper.update(null, new LambdaUpdateWrapper<HospitalDO>()
                .eq(HospitalDO::getId, id)
                .set(HospitalDO::getOrgId, request.orgId() == null ? existing.getOrgId() : request.orgId())
                .set(HospitalDO::getCode, code)
                .set(HospitalDO::getName, request.name().trim())
                .set(HospitalDO::getLevel, trimToNull(request.level()))
                .set(HospitalDO::getNature, trimToNull(request.nature()))
                .set(HospitalDO::getAddress, trimToNull(request.address()))
                .set(HospitalDO::getPhone, trimToNull(request.phone()))
                .set(HospitalDO::getBedCount, request.bedCount())
                .set(HospitalDO::getSortOrder, request.sortOrder() == null ? existing.getSortOrder() : request.sortOrder())
                .set(HospitalDO::getStatus, request.status() == null ? existing.getStatus() : request.status())
                .set(HospitalDO::getLogoUrl, logoUrl)
                .set(HospitalDO::getRemark, trimToNull(request.remark()))
                .set(HospitalDO::getUpdateBy, currentUsername())
                .set(HospitalDO::getUpdateTime, LocalDateTime.now()));
        return toVO(requireHospital(id));
    }

    @Override
    @BisAudit(action = "hospital:status", targetType = "hospital", targetId = "#id")
    @Transactional
    public void updateStatus(Long id, Integer status) {
        requireHospital(id);
        requireSuperAdmin("仅超级管理员可启用或停用医院");
        hospitalMapper.update(null, new LambdaUpdateWrapper<HospitalDO>()
                .eq(HospitalDO::getId, id)
                .set(HospitalDO::getStatus, status)
                .set(HospitalDO::getUpdateBy, currentUsername())
                .set(HospitalDO::getUpdateTime, LocalDateTime.now()));
    }

    @Override
    @BisAudit(action = "hospital:delete", targetType = "hospital", targetId = "#id")
    @Transactional
    public void delete(Long id) {
        requireHospital(id);
        requireSuperAdmin("仅超级管理员可删除医院");
        List<String> references = referenceSummary(id);
        if (!references.isEmpty()) {
            throw new BizException(ErrorCode.CONFLICT,
                    "医院下仍有业务数据，不能删除：" + String.join("、", references) + "。可改为停用");
        }
        hospitalMapper.deleteById(id);
        logoStorage.delete(id);
    }

    @Override
    @BisAudit(action = "hospital:logo", targetType = "hospital", targetId = "#id")
    @Transactional
    public HospitalVO updateLogo(Long id, MultipartFile file) {
        requireHospital(id);
        requireSuperAdmin("仅超级管理员可修改医院 Logo");
        HospitalLogoStorage.StoredLogo stored = logoStorage.save(id, file);
        hospitalMapper.update(null, new LambdaUpdateWrapper<HospitalDO>()
                .eq(HospitalDO::getId, id)
                .set(HospitalDO::getLogoUrl, stored.publicUrl() + "?v=" + System.currentTimeMillis())
                .set(HospitalDO::getUpdateBy, currentUsername())
                .set(HospitalDO::getUpdateTime, LocalDateTime.now()));
        return toVO(requireHospital(id));
    }

    @Override
    public List<HospitalPublicVO> listEnabledForLogin() {
        return hospitalMapper.selectEnabledForPublic().stream()
                .map(hospital -> new HospitalPublicVO(hospital.getId(), hospital.getName(), hospital.getLogoUrl()))
                .toList();
    }

    /**
     * 汇总各业务模块在该医院下仍未删除的数据，形如「科室 3 条」。
     */
    private List<String> referenceSummary(Long hospitalId) {
        List<String> references = new ArrayList<>();
        referenceCheckers.orderedStream()
                .sorted(Comparator.comparing(HospitalReferenceChecker::referenceName))
                .forEach(checker -> {
                    long count = checker.countReferences(hospitalId);
                    if (count > 0) {
                        references.add(checker.referenceName() + " " + count + " 条");
                    }
                });
        return references;
    }

    private void requireSuperAdmin(String message) {
        if (!userHospitalService.isSuperAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, message);
        }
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
        return new HospitalVO(entity.getId(), entity.getOrgId(), entity.getCode(), entity.getName(),
                entity.getLevel(), entity.getNature(), entity.getAddress(), entity.getPhone(),
                entity.getBedCount(), entity.getSortOrder(), entity.getStatus(), entity.getLogoUrl(),
                entity.getRemark(), entity.getCreateTime());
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
