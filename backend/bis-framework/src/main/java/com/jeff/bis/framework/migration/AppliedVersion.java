package com.jeff.bis.framework.migration;

import java.time.LocalDateTime;

/**
 * 已执行的迁移版本记录（来自 {@code BIS_SCHEMA_VERSION} 表）。
 *
 * @param version     版本号
 * @param scriptName  脚本文件名
 * @param checksum    执行时的脚本校验和
 * @param appliedAt   执行时间
 */
public record AppliedVersion(String version, String scriptName, String checksum, LocalDateTime appliedAt) {
}
