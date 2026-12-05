package com.jeff.bis.patient.support;

/**
 * 患者敏感字段脱敏：证件号、手机号、地址在列表中默认脱敏展示。
 *
 * <p>规则（保留首尾可识别部分，中间以 {@code *} 代替）：
 * <ul>
 *   <li>证件号：长度 &ge; 9 时保留前 4 位与后 4 位；5~8 位保留前 2 位与后 2 位；其余全部掩码；</li>
 *   <li>手机号：长度 &ge; 8 时保留前 3 位与后 4 位；3~7 位保留首尾各 1 位；其余全部掩码；</li>
 *   <li>地址：长度 &gt; 6 时保留前 6 个字符并追加固定 6 个 {@code *}（不暴露详细门牌与长度）；其余全部掩码。</li>
 * </ul>
 */
public final class SensitiveMasker {

    private static final char MASK = '*';
    private static final int ADDRESS_VISIBLE_PREFIX = 6;
    private static final int ADDRESS_MASK_LENGTH = 6;

    private SensitiveMasker() {
    }

    /**
     * 证件号脱敏，如 {@code 110101********1234}。
     */
    public static String maskIdNo(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        int length = value.length();
        if (length >= 9) {
            return keep(value, 4, 4);
        }
        if (length >= 5) {
            return keep(value, 2, 2);
        }
        return repeatMask(length);
    }

    /**
     * 手机号脱敏，如 {@code 138****1234}。
     */
    public static String maskPhone(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        int length = value.length();
        if (length >= 8) {
            return keep(value, 3, 4);
        }
        if (length >= 3) {
            return keep(value, 1, 1);
        }
        return repeatMask(length);
    }

    /**
     * 地址脱敏：只保留前 6 个字符，其余以固定长度掩码代替。
     */
    public static String maskAddress(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if (value.length() <= ADDRESS_VISIBLE_PREFIX) {
            return repeatMask(ADDRESS_MASK_LENGTH);
        }
        return value.substring(0, ADDRESS_VISIBLE_PREFIX) + repeatMask(ADDRESS_MASK_LENGTH);
    }

    private static String keep(String value, int prefix, int suffix) {
        int maskLength = value.length() - prefix - suffix;
        return value.substring(0, prefix) + repeatMask(maskLength) + value.substring(value.length() - suffix);
    }

    private static String repeatMask(int length) {
        return String.valueOf(MASK).repeat(Math.max(length, 0));
    }
}
