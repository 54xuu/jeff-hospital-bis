package com.jeff.bis.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.patient.constant.PatientPermissions;
import com.jeff.bis.patient.entity.PatientDO;
import com.jeff.bis.patient.mapper.PatientMapper;
import com.jeff.bis.patient.service.PatientService;
import com.jeff.bis.patient.support.IdCardValidator;
import com.jeff.bis.patient.support.PinyinCode;
import com.jeff.bis.patient.support.SensitiveMasker;
import com.jeff.bis.patient.vo.PatientPageQuery;
import com.jeff.bis.patient.vo.PatientSaveRequest;
import com.jeff.bis.patient.vo.PatientVO;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.UserHospitalService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 患者管理实现。
 *
 * <p>医院数据范围：指定 {@code hospitalId} 时校验访问权；详情读取校验所属医院访问权，写入类操作要求所属医院启用。
 * 列表中的证件号、手机号、地址脱敏；详情返回完整值（由 Controller 的 {@code patient:detail} 权限码把关）；
 * 新增 / 编辑的响应同样按是否持有 {@code patient:detail} 决定返回完整值还是脱敏值。
 * 查看、修改、删除通过 {@link BisAudit} 写入审计，切面只记录操作者、动作、对象与结果，不含敏感明文。
 */
@Service
public class PatientServiceImpl implements PatientService {

    private static final int STATUS_ENABLED = 1;

    private final PatientMapper patientMapper;
    private final CurrentUserService currentUserService;
    private final UserHospitalService userHospitalService;

    public PatientServiceImpl(PatientMapper patientMapper,
                              CurrentUserService currentUserService,
                              UserHospitalService userHospitalService) {
        this.patientMapper = patientMapper;
        this.currentUserService = currentUserService;
        this.userHospitalService = userHospitalService;
    }

    @Override
    public PageResult<PatientVO> page(PatientPageQuery query) {
        LambdaQueryWrapper<PatientDO> wrapper = new LambdaQueryWrapper<>();
        if (query.getHospitalId() != null) {
            userHospitalService.assertHospitalAccess(query.getHospitalId());
            wrapper.eq(PatientDO::getHospitalId, query.getHospitalId());
        } else {
            List<Long> scopeHospitalIds = scopeHospitalIds();
            if (scopeHospitalIds != null) {
                if (scopeHospitalIds.isEmpty()) {
                    return PageResult.of(List.of(), 0);
                }
                wrapper.in(PatientDO::getHospitalId, scopeHospitalIds);
            }
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(condition -> condition
                    .like(PatientDO::getName, keyword)
                    .or().like(PatientDO::getPatientNo, keyword)
                    .or().like(PatientDO::getIdNo, keyword)
                    .or().like(PatientDO::getPhone, keyword));
        }
        if (query.getStatus() != null) {
            wrapper.eq(PatientDO::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(PatientDO::getCreateTime).orderByDesc(PatientDO::getId);
        IPage<PatientDO> page = patientMapper.selectPage(query.toPage(), wrapper);
        return PageResult.of(page.getRecords().stream().map(PatientServiceImpl::toMaskedVO).toList(),
                page.getTotal());
    }

    @Override
    @BisAudit(action = "patient:view", targetType = "patient", targetId = "#id")
    public PatientVO detail(Long id) {
        PatientDO existing = requirePatient(id);
        userHospitalService.assertHospitalAccess(existing.getHospitalId());
        return toFullVO(existing);
    }

    @Override
    @BisAudit(action = "patient:create", targetType = "patient")
    @Transactional
    public PatientVO create(PatientSaveRequest request) {
        Long hospitalId = request.hospitalId();
        userHospitalService.requireActiveHospital(hospitalId);
        String patientNo = request.patientNo().trim();
        String idNo = trimToNull(request.idNo());
        validateIdNo(request.idType(), idNo);
        ensurePatientNoAvailable(hospitalId, patientNo, null);
        ensureIdNoAvailable(hospitalId, idNo, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        PatientDO entity = new PatientDO();
        entity.setHospitalId(hospitalId);
        // 建档科室取建档人所属科室：科室级数据范围据此收窄；无员工档案时留空
        entity.setDeptId(currentUserService.currentDeptId());
        entity.setPatientNo(patientNo);
        entity.setName(request.name().trim());
        entity.setGender(trimToNull(request.gender()));
        entity.setBirthday(request.birthday());
        entity.setIdType(trimToNull(request.idType()));
        entity.setIdNo(idNo);
        entity.setPhone(trimToNull(request.phone()));
        entity.setAddress(trimToNull(request.address()));
        entity.setInsuranceNo(trimToNull(request.insuranceNo()));
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setPinyinCode(PinyinCode.of(request.name()));
        entity.setEthnicity(trimToNull(request.ethnicity()));
        entity.setMaritalStatus(trimToNull(request.maritalStatus()));
        entity.setOccupation(trimToNull(request.occupation()));
        entity.setWorkUnit(trimToNull(request.workUnit()));
        entity.setBloodType(trimToNull(request.bloodType()));
        entity.setContactName(trimToNull(request.contactName()));
        entity.setContactPhone(trimToNull(request.contactPhone()));
        entity.setContactRelation(trimToNull(request.contactRelation()));
        entity.setDeleted(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        insert(entity);
        return toResponseVO(entity);
    }

    @Override
    @BisAudit(action = "patient:update", targetType = "patient", targetId = "#id")
    @Transactional
    public PatientVO update(Long id, PatientSaveRequest request) {
        PatientDO existing = requirePatient(id);
        userHospitalService.requireActiveHospital(existing.getHospitalId());
        if (!existing.getHospitalId().equals(request.hospitalId())) {
            throw new BizException(ErrorCode.CONFLICT, "患者所属医院创建后不可修改");
        }
        String patientNo = request.patientNo().trim();
        // 列表接口返回的是脱敏值：客户端原样提交脱敏值时应保留原值，而不是把掩码写进库
        String idNo = keepIfMasked(trimToNull(request.idNo()), existing.getIdNo(),
                value -> SensitiveMasker.maskIdNo(value));
        String phone = keepIfMasked(trimToNull(request.phone()), existing.getPhone(),
                value -> SensitiveMasker.maskPhone(value));
        String address = keepIfMasked(trimToNull(request.address()), existing.getAddress(),
                value -> SensitiveMasker.maskAddress(value));
        String contactPhone = keepIfMasked(trimToNull(request.contactPhone()), existing.getContactPhone(),
                value -> SensitiveMasker.maskPhone(value));
        validateIdNo(request.idType(), idNo);
        ensurePatientNoAvailable(existing.getHospitalId(), patientNo, id);
        ensureIdNoAvailable(existing.getHospitalId(), idNo, id);
        patientMapper.update(null, new LambdaUpdateWrapper<PatientDO>()
                .eq(PatientDO::getId, id)
                .set(PatientDO::getPatientNo, patientNo)
                .set(PatientDO::getName, request.name().trim())
                .set(PatientDO::getGender, trimToNull(request.gender()))
                .set(PatientDO::getBirthday, request.birthday())
                .set(PatientDO::getIdType, trimToNull(request.idType()))
                .set(PatientDO::getIdNo, idNo)
                .set(PatientDO::getPhone, phone)
                .set(PatientDO::getAddress, address)
                .set(PatientDO::getInsuranceNo, trimToNull(request.insuranceNo()))
                .set(PatientDO::getPinyinCode, PinyinCode.of(request.name()))
                .set(PatientDO::getEthnicity, trimToNull(request.ethnicity()))
                .set(PatientDO::getMaritalStatus, trimToNull(request.maritalStatus()))
                .set(PatientDO::getOccupation, trimToNull(request.occupation()))
                .set(PatientDO::getWorkUnit, trimToNull(request.workUnit()))
                .set(PatientDO::getBloodType, trimToNull(request.bloodType()))
                .set(PatientDO::getContactName, trimToNull(request.contactName()))
                .set(PatientDO::getContactPhone, contactPhone)
                .set(PatientDO::getContactRelation, trimToNull(request.contactRelation()))
                .set(PatientDO::getStatus, request.status() == null ? existing.getStatus() : request.status())
                .set(PatientDO::getRemark, trimToNull(request.remark()))
                .set(PatientDO::getUpdateBy, currentUsername())
                .set(PatientDO::getUpdateTime, LocalDateTime.now()));
        return toResponseVO(requirePatient(id));
    }

    @Override
    @BisAudit(action = "patient:delete", targetType = "patient", targetId = "#id")
    @Transactional
    public void delete(Long id) {
        PatientDO existing = requirePatient(id);
        userHospitalService.requireActiveHospital(existing.getHospitalId());
        patientMapper.deleteById(id);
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

    private PatientDO requirePatient(Long id) {
        PatientDO patient = patientMapper.selectById(id);
        if (patient == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "患者不存在");
        }
        return patient;
    }

    private void ensurePatientNoAvailable(Long hospitalId, String patientNo, Long excludeId) {
        LambdaQueryWrapper<PatientDO> wrapper = new LambdaQueryWrapper<PatientDO>()
                .eq(PatientDO::getHospitalId, hospitalId)
                .eq(PatientDO::getPatientNo, patientNo);
        if (excludeId != null) {
            wrapper.ne(PatientDO::getId, excludeId);
        }
        if (patientMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该医院下患者编号已存在：" + patientNo);
        }
    }

    private void ensureIdNoAvailable(Long hospitalId, String idNo, Long excludeId) {
        if (idNo == null) {
            return;
        }
        LambdaQueryWrapper<PatientDO> wrapper = new LambdaQueryWrapper<PatientDO>()
                .eq(PatientDO::getHospitalId, hospitalId)
                .eq(PatientDO::getIdNo, idNo);
        if (excludeId != null) {
            wrapper.ne(PatientDO::getId, excludeId);
        }
        if (patientMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该医院下证件号已存在");
        }
    }

    /**
     * 唯一索引兜底：并发写入撞唯一约束时同样返回明确中文错误，而不是 500。
     * 达梦驱动把唯一冲突翻译成 {@link DataIntegrityViolationException}（{@code DuplicateKeyException} 的父类）。
     */
    private void insert(PatientDO entity) {
        try {
            patientMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "该医院下患者编号或证件号已存在：" + entity.getPatientNo());
        }
    }

    /**
     * 新增 / 编辑返回：仅在持有 {@code patient:detail} 权限时返回完整敏感字段，否则脱敏，
     * 避免通过保存响应绕过详情权限读取敏感值。
     */
    private PatientVO toResponseVO(PatientDO entity) {
        boolean canViewSensitive = currentUserService.requireCurrentUser().getAuthorityCodes()
                .contains(PatientPermissions.DETAIL);
        return canViewSensitive ? toFullVO(entity) : toMaskedVO(entity);
    }

    /**
     * 列表用：证件号、手机号、地址脱敏。
     */
    static PatientVO toMaskedVO(PatientDO entity) {
        return new PatientVO(entity.getId(), entity.getHospitalId(), entity.getDeptId(), entity.getPatientNo(),
                entity.getName(),
                entity.getPinyinCode(), entity.getGender(), entity.getBirthday(), PatientVO.ageOf(entity.getBirthday()),
                entity.getIdType(),
                SensitiveMasker.maskIdNo(entity.getIdNo()),
                SensitiveMasker.maskPhone(entity.getPhone()),
                SensitiveMasker.maskAddress(entity.getAddress()),
                entity.getInsuranceNo(), entity.getEthnicity(), entity.getMaritalStatus(), entity.getOccupation(),
                entity.getWorkUnit(), entity.getBloodType(), entity.getContactName(),
                SensitiveMasker.maskPhone(entity.getContactPhone()), entity.getContactRelation(),
                entity.getStatus(), entity.getRemark(), entity.getCreateTime());
    }

    /**
     * 详情用：返回完整敏感字段。
     */
    static PatientVO toFullVO(PatientDO entity) {
        return new PatientVO(entity.getId(), entity.getHospitalId(), entity.getDeptId(), entity.getPatientNo(),
                entity.getName(),
                entity.getPinyinCode(), entity.getGender(), entity.getBirthday(), PatientVO.ageOf(entity.getBirthday()),
                entity.getIdType(), entity.getIdNo(), entity.getPhone(), entity.getAddress(),
                entity.getInsuranceNo(), entity.getEthnicity(), entity.getMaritalStatus(), entity.getOccupation(),
                entity.getWorkUnit(), entity.getBloodType(), entity.getContactName(), entity.getContactPhone(),
                entity.getContactRelation(), entity.getStatus(), entity.getRemark(), entity.getCreateTime());
    }

    /**
     * 证件类型为居民身份证时校验校验位；其余类型只要求长度合法。
     */
    private static void validateIdNo(String idType, String idNo) {
        if (idNo == null || !"id_card".equals(idType)) {
            return;
        }
        if (!IdCardValidator.isValid(idNo)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "身份证号格式或校验位不正确");
        }
    }

    /**
     * 提交值与原有的脱敏值相同时保留原值（前端编辑页可能拿到的是列表里的脱敏数据）。
     */
    private static String keepIfMasked(String submitted, String existing, java.util.function.UnaryOperator<String> masker) {
        if (submitted == null || existing == null) {
            return submitted;
        }
        return submitted.equals(masker.apply(existing)) ? existing : submitted;
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String currentUsername() {
        return currentUserService.requireCurrentUser().getUsername();
    }
}
