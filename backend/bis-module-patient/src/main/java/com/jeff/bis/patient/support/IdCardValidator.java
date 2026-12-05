package com.jeff.bis.patient.support;

/**
 * 居民身份证号校验：18 位（末位可为 X）按 GB 11643 加权校验位验证。
 *
 * <p>只校验格式与校验位，不联网核验真实性；15 位老身份证号按格式放行（不做校验位校验）。
 */
public final class IdCardValidator {

    private static final int[] WEIGHTS = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
    private static final char[] CHECK_CODES = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};

    private IdCardValidator() {
    }

    /**
     * 是否为合法的身份证号格式。
     */
    public static boolean isValid(String idNo) {
        if (idNo == null) {
            return false;
        }
        String value = idNo.trim().toUpperCase();
        if (value.length() == 15) {
            return value.chars().allMatch(Character::isDigit);
        }
        if (value.length() != 18 || value.chars().limit(17).anyMatch(c -> !Character.isDigit(c))) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += (value.charAt(i) - '0') * WEIGHTS[i];
        }
        return CHECK_CODES[sum % 11] == value.charAt(17);
    }
}
