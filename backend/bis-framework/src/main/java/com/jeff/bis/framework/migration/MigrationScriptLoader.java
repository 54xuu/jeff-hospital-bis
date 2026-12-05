package com.jeff.bis.framework.migration;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 迁移脚本加载器：扫描 {@code V<版本>__<描述>.sql}，计算校验和，按版本号升序排列。
 */
public class MigrationScriptLoader {

    private static final Pattern FILE_NAME_PATTERN = Pattern.compile("^V([0-9]+(?:[._][0-9]+)*)__(.+)\\.sql$");

    private final ResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    public List<MigrationScript> load(String location) {
        Resource[] resources;
        try {
            resources = resourceResolver.getResources(location);
        } catch (IOException ex) {
            throw new MigrationException("迁移脚本目录读取失败：" + location, ex);
        }
        Map<String, MigrationScript> scripts = new LinkedHashMap<>();
        for (Resource resource : resources) {
            String fileName = resource.getFilename();
            if (fileName == null) {
                continue;
            }
            Matcher matcher = FILE_NAME_PATTERN.matcher(fileName);
            if (!matcher.matches()) {
                throw new MigrationException("迁移脚本命名不合法（应为 V<版本>__<描述>.sql）：" + fileName);
            }
            String version = matcher.group(1);
            MigrationScript script = new MigrationScript(version, matcher.group(2), fileName, checksum(resource), resource);
            MigrationScript duplicated = scripts.put(version, script);
            if (duplicated != null) {
                throw new MigrationException("迁移脚本版本号重复：V" + version
                        + "（" + duplicated.fileName() + " 与 " + fileName + "）");
            }
        }
        List<MigrationScript> sorted = new ArrayList<>(scripts.values());
        sorted.sort(Comparator.comparing(MigrationScript::version, MigrationScriptLoader::compareVersions));
        return sorted;
    }

    /**
     * 按数字段比较版本号：{@code 2 < 10}，{@code 1.2 < 1.10}。
     */
    public static int compareVersions(String left, String right) {
        String[] leftParts = left.split("[._]");
        String[] rightParts = right.split("[._]");
        int length = Math.max(leftParts.length, rightParts.length);
        for (int i = 0; i < length; i++) {
            int leftValue = i < leftParts.length ? Integer.parseInt(leftParts[i]) : 0;
            int rightValue = i < rightParts.length ? Integer.parseInt(rightParts[i]) : 0;
            if (leftValue != rightValue) {
                return Integer.compare(leftValue, rightValue);
            }
        }
        return 0;
    }

    private String checksum(Resource resource) {
        try (InputStream input = resource.getInputStream()) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.readAllBytes()));
        } catch (IOException | NoSuchAlgorithmException ex) {
            throw new MigrationException("迁移脚本校验和计算失败：" + resource.getFilename(), ex);
        }
    }
}
