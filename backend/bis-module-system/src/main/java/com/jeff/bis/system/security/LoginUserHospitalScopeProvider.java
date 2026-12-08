package com.jeff.bis.system.security;

import com.jeff.bis.framework.mybatis.HospitalScopeProvider;
import org.springframework.stereotype.Component;

/**
 * 医院数据范围来源：按当前登录用户给出范围。
 *
 * <p>没有登录态（启动初始化、定时任务、迁移）与超级管理员返回 {@code null}，不拼接医院条件；
 * 其余用户返回其授权医院，一个都没授权时返回空列表（查不到任何数据）。
 */
@Component
public class LoginUserHospitalScopeProvider implements HospitalScopeProvider {

    private final CurrentUserService currentUserService;

    public LoginUserHospitalScopeProvider(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    @Override
    public HospitalScope currentScope() {
        return currentUserService.currentUser()
                .filter(user -> !user.isSuperAdmin())
                .map(user -> new HospitalScope(user.getHospitalIds(), user.getDeptIds(), user.isDeptRestricted()))
                .orElse(null);
    }
}
