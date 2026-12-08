package com.jeff.bis.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.List;
import java.util.function.Function;

/**
 * 授权快照本地缓存：按用户缓存角色、权限码与授权医院，写入 60 秒后过期。
 *
 * <p>缓存的只是授权部分。账号是否停用或被删除不走缓存，每个请求都实时读用户行，
 * 因此停用账号总是立即生效，不依赖任何失效钩子。
 *
 * <p>授权变更（用户的角色或医院绑定、角色的权限或启停）由各服务调用 {@link #evictUser}、
 * {@link #evictRole} 主动失效，变更在用户的下一个请求生效。存在事务时推迟到提交之后执行：
 * 提交前就失效，并发请求可能把旧数据重新装回缓存；事务回滚则不应失效。
 *
 * <p>进程内缓存，各实例互不同步：绕过服务直接改库，或另一个实例上的变更，最迟 60 秒后生效。
 */
@Component
public class AuthorizationSnapshotCache {

    /** 默认条目上限（按用户数计），超出后按访问频率淘汰 */
    static final long DEFAULT_MAX_ENTRIES = 10_000;

    /** 默认过期时间 */
    static final Duration DEFAULT_TTL = Duration.ofSeconds(60);

    private final SysUserRoleMapper userRoleMapper;
    private final Cache<Long, Snapshot> cache;

    @Autowired
    public AuthorizationSnapshotCache(SysUserRoleMapper userRoleMapper) {
        this(userRoleMapper, DEFAULT_TTL, DEFAULT_MAX_ENTRIES);
    }

    AuthorizationSnapshotCache(SysUserRoleMapper userRoleMapper, Duration ttl, long maxEntries) {
        this.userRoleMapper = userRoleMapper;
        this.cache = Caffeine.newBuilder()
                .maximumSize(maxEntries)
                .expireAfterWrite(ttl)
                .build();
    }

    /**
     * 读取授权快照；未命中时用 {@code loader} 加载并写入缓存。
     */
    public Snapshot get(Long userId, Function<Long, Snapshot> loader) {
        return cache.get(userId, loader);
    }

    /**
     * 用户的角色或医院绑定变更后调用。
     */
    public void evictUser(Long userId) {
        afterCommit(() -> cache.invalidate(userId));
    }

    /**
     * 角色的权限或启停变更后调用；失效持有该角色的全部用户。
     */
    public void evictRole(Long roleId) {
        List<Long> userIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRoleDO>()
                        .eq(SysUserRoleDO::getRoleId, roleId))
                .stream().map(SysUserRoleDO::getUserId).distinct().toList();
        afterCommit(() -> cache.invalidateAll(userIds));
    }

    /**
     * 全部失效；权限码目录变化（影响超级管理员的权限展开）时使用。
     */
    public void evictAll() {
        afterCommit(cache::invalidateAll);
    }

    /**
     * 当前缓存条目数，供监控与测试使用。容量淘汰由缓存延后执行，这里先完成待处理的清理再计数。
     */
    public long estimatedSize() {
        cache.cleanUp();
        return cache.estimatedSize();
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /**
     * 用户的授权部分：角色、权限码、服务端校验用的权限集合、生效院区范围与科室范围。
     *
     * @param roleCodes        启用的角色编码
     * @param permissions      角色授予的原始权限码
     * @param authorityCodes   服务端校验用：权限码 + {@code ROLE_角色编码}，超级管理员展开权限码目录
     * @param hospitalIds      生效院区（角色机构范围与授权院区的交集）
     * @param defaultHospitalId 默认院区
     * @param deptIds          限定科室（含子科室）
     * @param deptRestricted   是否收窄到科室
     */
    public record Snapshot(List<String> roleCodes,
                           List<String> permissions,
                           List<String> authorityCodes,
                           List<Long> hospitalIds,
                           Long defaultHospitalId,
                           List<Long> deptIds,
                           boolean deptRestricted) {
    }
}
