/**
 * 医院管理模块（bis-module-hospital）。
 *
 * <p>职责范围：医院主数据（编码唯一、等级、性质、床位数、状态等），医院为全系统顶层维度，
 * 科室与患者等业务表均携带 {@code hospital_id}；所有读写按当前用户授权医院做服务端隔离。
 * 同时实现 {@link com.jeff.bis.system.service.HospitalInfoProvider}，供系统管理模块回填医院编码与名称。
 */
package com.jeff.bis.hospital;
