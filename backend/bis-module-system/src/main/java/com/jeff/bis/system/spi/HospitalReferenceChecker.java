package com.jeff.bis.system.spi;

/**
 * 医院引用检查扩展点：业务模块实现后，医院模块在删除医院前汇总该医院下仍未删除的业务数据。
 *
 * <p>医院是全系统顶层维度，删除前必须确认没有业务数据挂在它下面。新增带 {@code HOSPITAL_ID} 的业务表时，
 * 在本模块内实现本接口并登记为 Spring Bean 即可，医院模块不需要依赖业务模块。
 */
public interface HospitalReferenceChecker {

    /**
     * 返回在该医院下仍未删除的业务数据条数。
     */
    long countReferences(Long hospitalId);

    /**
     * 引用方名称，用于删除被拒绝时的提示，例如「科室」「患者」。
     */
    String referenceName();
}
