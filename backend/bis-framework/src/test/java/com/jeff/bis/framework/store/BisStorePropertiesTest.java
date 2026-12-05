package com.jeff.bis.framework.store;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 存储类型单元测试：默认值、大小写归一与非法取值拒绝。
 */
class BisStorePropertiesTest {

    @Test
    void defaultIsRedis() {
        BisStoreProperties properties = new BisStoreProperties();
        properties.afterPropertiesSet();

        assertThat(properties.getType()).isEqualTo("redis");
        assertThat(properties.isRedis()).isTrue();
        assertThat(properties.isMemory()).isFalse();
    }

    @Test
    void memoryIsCaseInsensitiveAndTrimmed() {
        BisStoreProperties properties = new BisStoreProperties();
        properties.setType(" Memory ");

        properties.afterPropertiesSet();

        assertThat(properties.getType()).isEqualTo("memory");
        assertThat(properties.isMemory()).isTrue();
    }

    @Test
    void unknownTypeIsRejected() {
        BisStoreProperties properties = new BisStoreProperties();
        properties.setType("mysql");

        assertThatThrownBy(properties::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("存储类型不合法");
    }

    @Test
    void nonPositiveMaxEntriesIsRejected() {
        BisStoreProperties properties = new BisStoreProperties();
        properties.setMaxEntries(0);

        assertThatThrownBy(properties::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("max-entries");
    }
}
