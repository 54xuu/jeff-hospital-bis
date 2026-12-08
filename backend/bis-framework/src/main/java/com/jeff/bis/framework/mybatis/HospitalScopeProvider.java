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
     * @param hospitalIds   授权院区 ID；空列表表示一个院区都不可见，应当查不到任何数据
     * @param deptIds       限定科室 ID（含子科室）；仅在 {@code deptRestricted} 为 true 时生效
     * @param deptRestricted 是否把范围收窄到科室：角色只绑定了科室时为 true；绑定了医院或院区时为 false
     */
    record HospitalScope(List<Long> hospitalIds, List<Long> deptIds, boolean deptRestricted) {

        public HospitalScope {
            hospitalIds = List.copyOf(hospitalIds);
            deptIds = List.copyOf(deptIds);
        }

        /**
         * 不做科室收窄的范围（院区级）。
         */
        public HospitalScope(List<Long> hospitalIds) {
            this(hospitalIds, List.of(), false);
        }
    }
}
