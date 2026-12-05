package com.jeff.bis.framework.security;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 密码策略校验：长度、复杂度与有效期。
 *
 * <p>只做「密码本身是否合规」的判断；是否与历史密码重复、是否与用户名相同由调用方结合数据库判断
 * （历史密码需要查库，框架不依赖持久层）。
 */
@Component
public class PasswordPolicy {

    private final PasswordPolicyProperties properties;

    public PasswordPolicy(PasswordPolicyProperties properties) {
        this.properties = properties;
    }

    public PasswordPolicyProperties properties() {
        return properties;
    }

    /**
     * 校验密码复杂度与长度；不合规时抛出 400 与中文原因（一次性列出全部不满足项）。
     *
     * @param password 新密码
     * @param username 用户名；密码与用户名相同或包含用户名时拒绝
     */
    public void validate(String password, String username) {
        List<String> problems = new ArrayList<>();
        if (password == null || password.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码不能为空");
        }
        if (password.length() < properties.getMinLength()) {
            problems.add("长度不能少于 " + properties.getMinLength() + " 位");
        }
        if (password.length() > properties.getMaxLength()) {
            problems.add("长度不能超过 " + properties.getMaxLength() + " 位");
        }
        if (properties.isRequireUppercase() && password.chars().noneMatch(Character::isUpperCase)) {
            problems.add("需包含大写字母");
        }
        if (properties.isRequireLowercase() && password.chars().noneMatch(Character::isLowerCase)) {
            problems.add("需包含小写字母");
        }
        if (properties.isRequireDigit() && password.chars().noneMatch(Character::isDigit)) {
            problems.add("需包含数字");
        }
        if (properties.isRequireSymbol() && password.chars().allMatch(Character::isLetterOrDigit)) {
            problems.add("需包含符号");
        }
        if (username != null && !username.isBlank()
                && password.toLowerCase().contains(username.toLowerCase())) {
            problems.add("不能包含用户名");
        }
        if (!problems.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码不符合要求：" + String.join("、", problems));
        }
    }

    /**
     * 密码是否已过期；未开启有效期时永不过期。
     *
     * @param passwordUpdatedAt 最近一次修改密码的时间；为空视为已过期（要求用户改密）
     */
    public boolean isExpired(LocalDateTime passwordUpdatedAt) {
        if (properties.maxAge() == null) {
            return false;
        }
        if (passwordUpdatedAt == null) {
            return true;
        }
        return passwordUpdatedAt.plus(properties.maxAge()).isBefore(LocalDateTime.now());
    }
}
