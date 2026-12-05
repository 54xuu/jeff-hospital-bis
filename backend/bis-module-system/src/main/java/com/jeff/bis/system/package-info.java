/**
 * 系统管理模块（bis-module-system）。
 *
 * <p>职责范围：认证（登录 / 登出 / Redis 会话 / 失败锁定）、用户、角色、权限码目录、
 * 用户与授权医院绑定、审计落库。
 *
 * <p>对外能力：{@link com.jeff.bis.system.service.UserHospitalService} 供医院、科室、患者等
 * 业务模块做医院数据范围隔离；{@link com.jeff.bis.system.service.HospitalInfoProvider} 由医院模块实现，
 * 用于回填授权医院的编码与名称。
 */
package com.jeff.bis.system;
