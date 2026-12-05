package com.jeff.bis.patient.support;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 患者辅助工具单元测试：拼音码、身份证校验位与年龄计算。
 */
class PatientSupportTest {

    @Test
    void pinyinCodeTakesFirstLettersUppercase() {
        assertThat(PinyinCode.of("张三")).isEqualTo("ZS");
        assertThat(PinyinCode.of("李 四")).isEqualTo("LS");
        assertThat(PinyinCode.of("王Xi")).isEqualTo("WXI");
        assertThat(PinyinCode.of("  ")).isNull();
        assertThat(PinyinCode.of(null)).isNull();
    }

    @Test
    void idCardChecksumIsValidated() {
        assertThat(IdCardValidator.isValid("110101199001011237")).isTrue();
        assertThat(IdCardValidator.isValid("11010119900101123X")).isFalse();
        assertThat(IdCardValidator.isValid("110101199001011234")).as("校验位应为 7").isFalse();
        assertThat(IdCardValidator.isValid("12345")).isFalse();
        assertThat(IdCardValidator.isValid("110101900101123")).as("15 位老号按格式放行").isTrue();
    }

    @Test
    void ageIsComputedFromBirthday() {
        assertThat(com.jeff.bis.patient.vo.PatientVO.ageOf(LocalDate.now().minusYears(30))).isEqualTo(30);
        assertThat(com.jeff.bis.patient.vo.PatientVO.ageOf(LocalDate.now().plusDays(1))).isZero();
        assertThat(com.jeff.bis.patient.vo.PatientVO.ageOf(null)).isNull();
    }
}
