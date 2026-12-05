package com.jeff.bis.patient.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 敏感字段脱敏单元测试：证件号、手机号、地址的掩码规则与边界值。
 */
class SensitiveMaskerTest {

    @Test
    void idNoKeepsFirstFourAndLastFour() {
        assertThat(SensitiveMasker.maskIdNo("110101199001011234")).isEqualTo("1101**********1234");
        assertThat(SensitiveMasker.maskIdNo("110101199001011234")).doesNotContain("19900101");
    }

    @Test
    void shortIdNoKeepsTwoCharactersOnEachSide() {
        assertThat(SensitiveMasker.maskIdNo("12345678")).isEqualTo("12****78");
        assertThat(SensitiveMasker.maskIdNo("12345")).isEqualTo("12*45");
    }

    @Test
    void tooShortIdNoIsFullyMasked() {
        assertThat(SensitiveMasker.maskIdNo("1234")).isEqualTo("****");
        assertThat(SensitiveMasker.maskIdNo("1")).isEqualTo("*");
    }

    @Test
    void phoneKeepsFirstThreeAndLastFour() {
        assertThat(SensitiveMasker.maskPhone("13812345678")).isEqualTo("138****5678");
        assertThat(SensitiveMasker.maskPhone("13812345678")).doesNotContain("1234");
    }

    @Test
    void shortPhoneKeepsFirstAndLastCharacter() {
        assertThat(SensitiveMasker.maskPhone("1234567")).isEqualTo("1*****7");
        assertThat(SensitiveMasker.maskPhone("123")).isEqualTo("1*3");
        assertThat(SensitiveMasker.maskPhone("12")).isEqualTo("**");
    }

    @Test
    void addressKeepsOnlyPrefix() {
        String masked = SensitiveMasker.maskAddress("北京市海淀区中关村大街1号院3号楼502室");

        assertThat(masked).isEqualTo("北京市海淀区******");
        assertThat(masked).doesNotContain("3号楼502室");
    }

    @Test
    void shortAddressIsFullyMasked() {
        assertThat(SensitiveMasker.maskAddress("北京市")).isEqualTo("******");
    }

    @Test
    void nullAndEmptyValuesAreKept() {
        assertThat(SensitiveMasker.maskIdNo(null)).isNull();
        assertThat(SensitiveMasker.maskPhone("")).isEmpty();
        assertThat(SensitiveMasker.maskAddress(null)).isNull();
    }
}
