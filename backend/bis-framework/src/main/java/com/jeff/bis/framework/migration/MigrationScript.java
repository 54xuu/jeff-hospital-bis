package com.jeff.bis.framework.migration;

import org.springframework.core.io.Resource;

/**
 * 一个迁移脚本。
 *
 * @param version     版本号（文件名 {@code V<版本>__<描述>.sql} 中 V 后的部分，如 {@code 1}、{@code 2.1}）
 * @param description 描述（文件名双下划线后的部分）
 * @param fileName    脚本文件名
 * @param checksum    脚本内容的 SHA-256 十六进制校验和
 * @param resource    脚本资源
 */
public record MigrationScript(
        String version,
        String description,
        String fileName,
        String checksum,
        Resource resource) {
}
