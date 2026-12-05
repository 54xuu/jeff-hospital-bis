package com.jeff.bis.patient.support;

import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;
import net.sourceforge.pinyin4j.format.exception.BadHanyuPinyinOutputFormatCombination;

/**
 * 姓名拼音码：取每个汉字拼音的首字母并大写，非汉字原样保留并大写。
 *
 * <p>例：{@code 张三} → {@code ZS}，{@code 李Xi} → {@code LXI}。多音字取 pinyin4j 的第一个读音，
 * 用于快速检索而不是精确排序，因此不再维护多音字表。
 */
public final class PinyinCode {

    private static final int MAX_LENGTH = 128;

    private PinyinCode() {
    }

    /**
     * 生成拼音码；入参为空时返回 {@code null}。
     */
    public static String of(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        HanyuPinyinOutputFormat format = new HanyuPinyinOutputFormat();
        format.setCaseType(HanyuPinyinCaseType.UPPERCASE);
        format.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        format.setVCharType(HanyuPinyinVCharType.WITH_V);

        StringBuilder code = new StringBuilder();
        for (char character : name.trim().toCharArray()) {
            if (Character.isWhitespace(character)) {
                continue;
            }
            String[] pinyin;
            try {
                pinyin = PinyinHelper.toHanyuPinyinStringArray(character, format);
            } catch (BadHanyuPinyinOutputFormatCombination ex) {
                // 格式固定，不会发生；发生也退化为原字符，不影响保存
                pinyin = null;
            }
            if (pinyin != null && pinyin.length > 0 && pinyin[0] != null && !pinyin[0].isEmpty()) {
                code.append(pinyin[0].charAt(0));
            } else {
                code.append(Character.toUpperCase(character));
            }
        }
        String result = code.toString();
        return result.length() > MAX_LENGTH ? result.substring(0, MAX_LENGTH) : result;
    }
}
