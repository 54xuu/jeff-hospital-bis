package com.jeff.bis.framework.mybatis;

/**
 * 医院数据范围登记入口：各业务模块在装配时把自己的表登记到 {@link HospitalScopeTableRegistry}。
 *
 * <p>放在框架里而不是集中在某个模块，是为了「表跟着模块走」：模块被删掉时它的登记也一起消失，
 * 复制成新系统时只需改本模块的这一处。
 */
@FunctionalInterface
public interface HospitalScopeContributor {

    /**
     * 登记本模块的表。
     */
    void contribute(HospitalScopeTableRegistry registry);
}
