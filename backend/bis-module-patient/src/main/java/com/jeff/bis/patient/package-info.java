/**
 * 患者管理模块（bis-module-patient）。
 *
 * <p>职责范围：患者主数据（所属医院、院内唯一患者编号与证件号、联系方式等），列表默认脱敏展示，
 * 查看完整敏感字段需 {@code patient:detail} 权限；查看 / 修改 / 删除写入审计；
 * 所有读写按当前用户授权医院做服务端隔离。
 */
package com.jeff.bis.patient;
