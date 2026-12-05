package com.jeff.bis.framework.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 应用标识单元测试：默认值、合法性校验与派生命名空间。
 */
class BisAppPropertiesTest {

    @Test
    void defaultKeyIsBis() {
        BisAppProperties properties = new BisAppProperties();
        properties.afterPropertiesSet();

        assertThat(properties.getKey()).isEqualTo("bis");
        assertThat(properties.cookieName()).isEqualTo("bis_SESSION");
        assertThat(properties.redisNamespace()).isEqualTo("bis:");
    }

    @Test
    void customKeyDerivesCookieNameAndRedisNamespace() {
        BisAppProperties properties = new BisAppProperties();
        properties.setKey(" his_portal-2 ");
        properties.afterPropertiesSet();

        assertThat(properties.getKey()).isEqualTo("his_portal-2");
        assertThat(properties.cookieName()).isEqualTo("his_portal-2_SESSION");
        assertThat(properties.redisNamespace()).isEqualTo("his_portal-2:");
    }

    @Test
    void invalidKeysAreRejected() {
        for (String invalid : new String[]{null, "", "A", "HIS", "1bis", "his.x", "his:x", "b", "a".repeat(33)}) {
            BisAppProperties properties = new BisAppProperties();
            properties.setKey(invalid);
            assertThatThrownBy(properties::afterPropertiesSet)
                    .as("应用标识 %s 应被拒绝", invalid)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("应用标识不合法");
        }
    }

    @Test
    void twoLetterKeyIsAccepted() {
        BisAppProperties properties = new BisAppProperties();
        properties.setKey("h1");
        properties.afterPropertiesSet();

        assertThat(properties.getKey()).isEqualTo("h1");
    }
}
