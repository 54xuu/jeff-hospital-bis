package com.jeff.bis.system.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.UserHospitalService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 医院数据范围实现：基于当前请求刷新后的登录用户快照判断。
 */
@Service
public class UserHospitalServiceImpl implements UserHospitalService {

    private final CurrentUserService currentUserService;

    public UserHospitalServiceImpl(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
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
        if (isSuperAdmin()) {
            return;
        }
        if (hospitalId == null || !currentAuthorizedHospitalIds().contains(hospitalId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该医院的数据");
        }
    }
}
