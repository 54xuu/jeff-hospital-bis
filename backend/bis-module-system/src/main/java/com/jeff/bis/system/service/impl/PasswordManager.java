package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.security.PasswordPolicy;
import com.jeff.bis.framework.security.PasswordPolicyProperties;
import com.jeff.bis.system.entity.SysUserPasswordHistoryDO;
import com.jeff.bis.system.mapper.SysUserPasswordHistoryMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 密码策略落地：复杂度校验、历史重复校验与历史记录。
 *
 * <p>策略本身在框架的 {@link PasswordPolicy} 里；这里补上需要查库的两件事——
 * 不得与最近若干次的历史密码相同（需要历史表），以及每次修改后把新哈希追加进历史。
 */
@Component
public class PasswordManager {

    private final PasswordPolicy passwordPolicy;
    private final PasswordPolicyProperties properties;
    private final SysUserPasswordHistoryMapper historyMapper;
    private final PasswordEncoder passwordEncoder;

    public PasswordManager(PasswordPolicy passwordPolicy,
                           PasswordPolicyProperties properties,
                           SysUserPasswordHistoryMapper historyMapper,
                           PasswordEncoder passwordEncoder) {
        this.passwordPolicy = passwordPolicy;
        this.properties = properties;
        this.historyMapper = historyMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 校验新密码：复杂度 + 不得与最近 {@code historyCount} 次历史密码相同。
     *
     * @param userId   用户 ID；新建用户时传 {@code null}（没有历史）
     * @param username 用户名
     * @param password 新密码（明文，仅在内存中使用）
     */
    public void validateNewPassword(Long userId, String username, String password) {
        passwordPolicy.validate(password, username);
        if (userId == null || properties.getHistoryCount() <= 0) {
            return;
        }
        for (SysUserPasswordHistoryDO history : recentHashes(userId)) {
            if (passwordEncoder.matches(password, history.getPasswordHash())) {
                throw new BizException(ErrorCode.BAD_REQUEST,
                        "密码不能与最近 " + properties.getHistoryCount() + " 次使用过的密码相同");
            }
        }
    }

    /**
     * 把新密码的哈希追加进历史；只保留最近若干条，避免无限增长。
     */
    public void record(Long userId, String passwordHash) {
        if (userId == null) {
            return;
        }
        SysUserPasswordHistoryDO history = new SysUserPasswordHistoryDO();
        history.setUserId(userId);
        history.setPasswordHash(passwordHash);
        history.setCreateTime(LocalDateTime.now());
        historyMapper.insert(history);
        if (properties.getHistoryCount() > 0) {
            List<SysUserPasswordHistoryDO> hashes = recentHashes(userId);
            hashes.stream().skip(properties.getHistoryCount()).forEach(old -> historyMapper.deleteById(old.getId()));
        }
    }

    /**
     * 最近若干次的历史密码哈希，按时间倒序。
     */
    private List<SysUserPasswordHistoryDO> recentHashes(Long userId) {
        int limit = Math.max(properties.getHistoryCount(), 1);
        return historyMapper.selectList(new LambdaQueryWrapper<SysUserPasswordHistoryDO>()
                .eq(SysUserPasswordHistoryDO::getUserId, userId)
                .orderByDesc(SysUserPasswordHistoryDO::getCreateTime)
                .last("FETCH FIRST " + (limit + 1) + " ROWS ONLY"));
    }
}
