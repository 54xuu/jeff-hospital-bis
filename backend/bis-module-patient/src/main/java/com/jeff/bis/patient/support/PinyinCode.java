package com.jeff.bis.patient.support;

/**
 * 姓名拼音码：委托框架的 {@link com.jeff.bis.framework.common.PinyinCodes}，
 * 保留本类是为了患者模块内部调用与既有测试的稳定。
 */
public final class PinyinCode {

    private PinyinCode() {
    }

    /**
     * 生成拼音码；入参为空时返回 {@code null}。
     */
    public static String of(String name) {
        return com.jeff.bis.framework.common.PinyinCodes.of(name);
    }
}
