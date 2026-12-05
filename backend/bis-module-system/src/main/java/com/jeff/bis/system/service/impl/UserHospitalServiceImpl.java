package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.HospitalInfoProvider;
import com.jeff.bis.system.service.UserHospitalService;
import com.jeff.bis.system.vo.HospitalBrief;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 医院数据范围实现：基于当前请求刷新后的登录用户快照判断，
 * 并通过 {@link HospitalInfoProvider} 确认医院仍然存在（未被逻辑删除）。
 *
 * <p>医院模块未接入（没有 {@link HospitalInfoProvider} 实现）时不做存在性与状态校验。
 */
@Service
public class UserHospitalServiceImpl implements UserHospitalService {

    private static final int STATUS_ENABLED = 1;

    private final CurrentUserService currentUserService;
    private final ObjectProvider<HospitalInfoProvider> hospitalInfoProvider;

    public UserHospitalServiceImpl(CurrentUserService currentUserService,
                                   ObjectProvider<HospitalInfoProvider> hospitalInfoProvider) {
        this.currentUserService = currentUserService;
        this.hospitalInfoProvider = hospitalInfoProvider;
    }

    @Override
    public boolean isSuperAdmin() {
        return currentUserService.isSuperAdmin();
    }

    @Override
    public List<Long> currentAuthorizedHospitalIds() {
        return currentUserService.requireCurrentUser().getHospitalIds();
    }

    @Override
    public void assertHospitalAccess(Long hospitalId) {
        requireAccessible(hospitalId);
    }

    @Override
    public void requireActiveHospital(Long hospitalId) {
        HospitalBrief hospital = requireAccessible(hospitalId);
        if (hospital != null && hospital.status() != null && hospital.status() != STATUS_ENABLED) {
            throw new BizException(ErrorCode.CONFLICT, "医院已停用，不能进行写入操作");
        }
    }

    /**
     * 越权 403、医院不存在或已删除 404；返回医院简要信息，医院模块未接入时返回 {@code null}。
     */
    private HospitalBrief requireAccessible(Long hospitalId) {
        if (isSuperAdmin()) {
            if (hospitalId == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "医院 ID 不能为空");
            }
        } else if (hospitalId == null || !currentAuthorizedHospitalIds().contains(hospitalId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该医院的数据");
        }
        HospitalInfoProvider provider = hospitalInfoProvider.getIfAvailable();
        if (provider == null) {
            return null;
        }
        return provider.findByIds(List.of(hospitalId)).stream()
                .filter(hospital -> hospitalId.equals(hospital.id()))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "医院不存在或已删除"));
    }
}
