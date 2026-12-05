package com.jeff.bis.framework.mybatis;

import java.util.List;

/**
 * 当前请求的医院数据范围。
 *
 * <p>由系统管理模块按当前登录用户实现（见 {@code HospitalScopeProvider} 的实现类），
 * 框架只负责把范围翻译成 SQL 条件，不关心用户与会话。
 */
public interface HospitalScopeProvider {

    /**
     * 当前范围；返回 {@code null} 表示本次查询不限制医院。
     *
     * <p>以下情况返回不限制：没有登录态（启动初始化、定时任务、迁移）、超级管理员。
     */
    HospitalScope currentScope();

    /**
     * 医院范围。
     *
     * @param hospitalIds 授权医院 ID；空列表表示一个医院都没有授权，应当查不到任何数据
     */
    record HospitalScope(List<Long> hospitalIds) {

        public HospitalScope {
            hospitalIds = List.copyOf(hospitalIds);
        }
    }
}
