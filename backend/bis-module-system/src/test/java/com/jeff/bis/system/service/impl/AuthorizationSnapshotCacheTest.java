package com.jeff.bis.system.service.impl;

import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import com.jeff.bis.system.service.impl.AuthorizationSnapshotCache.Snapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 授权快照缓存单元测试：命中不重复加载、各类失效、过期、容量上限，以及事务提交后才失效。
 */
@ExtendWith(MockitoExtension.class)
class AuthorizationSnapshotCacheTest {

    private static final Long USER_A = 1001L;
    private static final Long USER_B = 1002L;
    private static final Long USER_C = 1003L;
    private static final Long ROLE_ID = 2001L;

    @Mock
    private SysUserRoleMapper userRoleMapper;

    private final AtomicInteger loads = new AtomicInteger();
    private final Function<Long, Snapshot> loader = userId -> {
        loads.incrementAndGet();
        return snapshot("role-" + userId);
    };

    private AuthorizationSnapshotCache cache;

    @BeforeEach
    void setUp() {
        cache = new AuthorizationSnapshotCache(userRoleMapper, Duration.ofSeconds(60), 100);
    }

    @Test
    void twentyReadsLoadOnce() {
        for (int i = 0; i < 20; i++) {
            assertThat(cache.get(USER_A, loader).roleCodes()).containsExactly("role-" + USER_A);
        }

        assertThat(loads.get()).isEqualTo(1);
        assertThat(cache.estimatedSize()).isEqualTo(1);
    }

    @Test
    void differentUsersLoadSeparately() {
        cache.get(USER_A, loader);
        cache.get(USER_B, loader);
        cache.get(USER_A, loader);

        assertThat(loads.get()).isEqualTo(2);
    }

    @Test
    void evictUserForcesReloadOnNextRead() {
        cache.get(USER_A, loader);
        cache.get(USER_B, loader);

        cache.evictUser(USER_A);
        cache.get(USER_A, loader);
        cache.get(USER_B, loader);

        assertThat(loads.get()).as("只重新加载被失效的用户").isEqualTo(3);
    }

    @Test
    void evictRoleInvalidatesOnlyUsersHoldingTheRole() {
        cache.get(USER_A, loader);
        cache.get(USER_B, loader);
        cache.get(USER_C, loader);
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole(USER_A, ROLE_ID), userRole(USER_B, ROLE_ID)));

        cache.evictRole(ROLE_ID);
        cache.get(USER_A, loader);
        cache.get(USER_B, loader);
        cache.get(USER_C, loader);

        assertThat(loads.get()).as("持有该角色的两个用户重新加载，未持有的仍命中").isEqualTo(5);
    }

    @Test
    void evictAllForcesReloadForEveryone() {
        cache.get(USER_A, loader);
        cache.get(USER_B, loader);

        cache.evictAll();
        cache.get(USER_A, loader);
        cache.get(USER_B, loader);

        assertThat(loads.get()).isEqualTo(4);
    }

    @Test
    void entriesExpireAfterTtl() throws InterruptedException {
        AuthorizationSnapshotCache shortLived = new AuthorizationSnapshotCache(userRoleMapper,
                Duration.ofMillis(150), 100);
        shortLived.get(USER_A, loader);
        shortLived.get(USER_A, loader);
        assertThat(loads.get()).isEqualTo(1);

        Thread.sleep(400);
        shortLived.get(USER_A, loader);

        assertThat(loads.get()).as("过期后重新加载，兜住未被主动失效的变更").isEqualTo(2);
    }

    @Test
    void maximumSizeBoundsEntries() {
        AuthorizationSnapshotCache bounded = new AuthorizationSnapshotCache(userRoleMapper, Duration.ofSeconds(60), 2);
        for (long id = 1; id <= 50; id++) {
            bounded.get(id, loader);
        }

        assertThat(bounded.estimatedSize()).isLessThanOrEqualTo(2);
    }

    @Test
    void evictionIsDeferredUntilAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            cache.get(USER_A, loader);

            cache.evictUser(USER_A);
            cache.get(USER_A, loader);
            assertThat(loads.get()).as("提交之前不失效，否则并发请求会把旧数据装回缓存").isEqualTo(1);

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            cache.get(USER_A, loader);
            assertThat(loads.get()).as("提交之后失效").isEqualTo(2);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void nothingIsEvictedWhenTransactionRollsBack() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            cache.get(USER_A, loader);

            cache.evictAll();
            TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                    synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            cache.get(USER_A, loader);

            assertThat(loads.get()).as("回滚的数据没有生效，缓存不应失效").isEqualTo(1);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void evictionIsImmediateWithoutTransaction() {
        cache.get(USER_A, loader);

        cache.evictUser(USER_A);
        cache.get(USER_A, loader);

        assertThat(loads.get()).isEqualTo(2);
    }

    private static Snapshot snapshot(String roleCode) {
        return new Snapshot(List.of(roleCode), List.of("patient:list"), List.of("ROLE_" + roleCode, "patient:list"),
                List.of(30L), 30L, List.of(), false);
    }

    private static SysUserRoleDO userRole(Long userId, Long roleId) {
        SysUserRoleDO relation = new SysUserRoleDO();
        relation.setUserId(userId);
        relation.setRoleId(roleId);
        return relation;
    }
}
