package com.jeff.bis.framework.store;

import org.junit.jupiter.api.Test;
import org.springframework.session.MapSession;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 进程内会话仓库单元测试：超时由最后访问时间决定，访问后续期，过期后不可再读到；
 * 读写均为副本，更换会话 ID 后旧 ID 作废。
 */
class InMemorySessionRepositoryTest {

    private static final Duration SHORT = Duration.ofMillis(300);

    private final InMemorySessionRepository repository = new InMemorySessionRepository(SHORT, 100);

    @Test
    void createSaveFindDelete() {
        MapSession session = repository.createSession();
        repository.save(session);

        MapSession loaded = repository.findById(session.getId());
        assertThat(loaded).isNotNull();
        assertThat(loaded.getId()).isEqualTo(session.getId());
        assertThat(session.getMaxInactiveInterval()).isEqualTo(SHORT);

        repository.deleteById(session.getId());

        assertThat(repository.findById(session.getId())).isNull();
    }

    @Test
    void readsReturnCopiesSoConcurrentRequestsDoNotShareState() {
        MapSession session = repository.createSession();
        repository.save(session);

        // 读取到的副本上的修改，在保存之前不影响已存储的会话
        repository.findById(session.getId()).setAttribute("k", "changed");
        String value = repository.findById(session.getId()).getAttribute("k");
        assertThat(value).isNull();
    }

    @Test
    void saveStoresSnapshot() {
        MapSession session = repository.createSession();
        repository.save(session);

        // 保存之后对原对象的修改不会渗入已存储的会话
        session.setAttribute("k", "later");
        String value = repository.findById(session.getId()).getAttribute("k");
        assertThat(value).isNull();
    }

    @Test
    void saveAfterSessionIdChangeInvalidatesOldId() {
        MapSession session = repository.createSession();
        session.setAttribute("k", "v");
        repository.save(session);
        String oldId = session.getId();
        String newId = session.changeSessionId();
        session.setAttribute("k", "v2");
        repository.save(session);

        // 登录时会更换会话 ID 防止会话固定：旧 ID 必须立即失效，属性随新 ID 保留
        assertThat(repository.findById(oldId)).isNull();
        String value = repository.findById(newId).getAttribute("k");
        assertThat(value).isEqualTo("v2");
    }

    @Test
    void missingSessionIsNull() {
        assertThat(repository.findById(null)).isNull();
        assertThat(repository.findById("no-such-session")).isNull();
    }

    @Test
    void sessionExpiresAfterInactivity() throws InterruptedException {
        MapSession session = repository.createSession();
        repository.save(session);

        Thread.sleep(800);

        assertThat(repository.findById(session.getId())).isNull();
    }

    @Test
    void accessExtendsExpiry() throws InterruptedException {
        MapSession session = repository.createSession();
        repository.save(session);

        // 200ms 时访问并保存：距创建 400ms 时已超过 300ms 的超时，但距最后访问只有 200ms
        Thread.sleep(200);
        MapSession loaded = repository.findById(session.getId());
        loaded.setLastAccessedTime(Instant.now());
        repository.save(loaded);
        Thread.sleep(200);
        assertThat(repository.findById(session.getId())).as("访问后应续期").isNotNull();

        // 之后不再访问，按最后访问时间过期
        Thread.sleep(500);
        assertThat(repository.findById(session.getId())).as("停止访问后应过期").isNull();
    }

    @Test
    void neverExpiringSessionIsKept() {
        InMemorySessionRepository unlimited = new InMemorySessionRepository(Duration.ofSeconds(-1), 100);
        MapSession session = unlimited.createSession();
        unlimited.save(session);

        assertThat(unlimited.findById(session.getId())).isNotNull();
    }

    @Test
    void sessionCountStaysWithinLimit() {
        InMemorySessionRepository bounded = new InMemorySessionRepository(SHORT, 2);
        for (int i = 0; i < 50; i++) {
            MapSession session = bounded.createSession();
            bounded.save(session);
        }

        assertThat(bounded.estimatedSize()).isLessThanOrEqualTo(2);
    }
}
