package com.jeff.bis.framework.security;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 密码策略单元测试：长度、复杂度、包含用户名与有效期。
 */
class PasswordPolicyTest {

    private final PasswordPolicyProperties properties = new PasswordPolicyProperties();
    private final PasswordPolicy policy = new PasswordPolicy(properties);

    @Test
    void acceptsCompliantPassword() {
        assertThatCode(() -> policy.validate("Abcd1234", "tester")).doesNotThrowAnyException();
    }

    @Test
    void listsAllUnsatisfiedRulesAtOnce() {
        assertThatThrownBy(() -> policy.validate("abc", "tester"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("长度不能少于 8 位")
                .hasMessageContaining("需包含大写字母")
                .hasMessageContaining("需包含数字")
                .satisfies(ex -> assertThat(((BizException) ex).getHttpStatus())
                        .isEqualTo(ErrorCode.BAD_REQUEST.getHttpStatus()));
    }

    @Test
    void rejectsPasswordContainingUsername() {
        assertThatThrownBy(() -> policy.validate("Tester123", "tester"))
                .hasMessageContaining("不能包含用户名");
    }

    @Test
    void symbolRuleCanBeEnabled() {
        properties.setRequireSymbol(true);

        assertThatThrownBy(() -> policy.validate("Abcd1234", "tester")).hasMessageContaining("需包含符号");
        assertThatCode(() -> policy.validate("Abcd1234!", "tester")).doesNotThrowAnyException();
    }

    @Test
    void passwordExpiresAfterConfiguredDays() {
        properties.setMaxAgeDays(90);

        assertThat(policy.isExpired(null)).as("从未记录修改时间视为已过期").isTrue();
        assertThat(policy.isExpired(LocalDateTime.now().minusDays(89))).isFalse();
        assertThat(policy.isExpired(LocalDateTime.now().minusDays(91))).isTrue();
    }

    @Test
    void noExpiryWhenMaxAgeIsZero() {
        properties.setMaxAgeDays(0);

        assertThat(policy.isExpired(null)).isFalse();
        assertThat(properties.maxAge()).isNull();
    }
}
