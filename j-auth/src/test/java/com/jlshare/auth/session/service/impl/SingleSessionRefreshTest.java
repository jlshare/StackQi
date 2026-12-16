package com.jlshare.auth.session.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.session.bean.SessionManageBean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisHashCommands;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SingleSessionRefreshTest {
    private static final byte[] KEY = "user:login:1001".getBytes(StandardCharsets.UTF_8);
    private static final byte[] FIELD = "SingleSessionPolicy".getBytes(StandardCharsets.UTF_8);
    private static final Duration MAX_LIFETIME = Duration.ofDays(30);

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final RedisConnection connection = mock(RedisConnection.class);
    private final RedisHashCommands hash = mock(RedisHashCommands.class);
    private final JwtService jwtService = mock(JwtService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final SingleSessionPolicy policy = new SingleSessionPolicy(
            redis, jwtService, new JwtTokenConfig(), mapper, MAX_LIFETIME);
    private final long now = System.currentTimeMillis();
    private final long newExpiry = now + Duration.ofDays(7).toMillis();

    @BeforeEach
    void setUp() {
        doAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            return callback.doInRedis(connection);
        }).when(redis).execute(ArgumentMatchers.<RedisCallback<List<Object>>>any());
        when(connection.hashCommands()).thenReturn(hash);
        when(connection.exec()).thenReturn(List.of(false, List.of(1L)));
    }

    private void givenSession(long loginTime) {
        String json = """
                {"sessionId":"S001","accessId":"A001","refreshId":"R001","loginTime":%d,
                 "deviceType":"PC","deviceId":"pc-1","deviceName":"办公室电脑"}
                """.formatted(loginTime);
        when(hash.hGet(KEY, FIELD)).thenReturn(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void rotateBothIdsAndRejectReusingTheOldRefreshId() throws Exception {
        long loginTime = now - Duration.ofDays(1).toMillis();
        givenSession(loginTime);
        policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", newExpiry);

        var json = ArgumentCaptor.forClass(byte[].class);
        var order = inOrder(connection, hash);
        order.verify(connection).watch(KEY);
        order.verify(hash).hGet(KEY, FIELD);
        order.verify(connection).multi();
        order.verify(hash).hSet(eq(KEY), eq(FIELD), json.capture());
        order.verify(hash).hpExpireAt(KEY, newExpiry, FIELD);
        order.verify(connection).exec();
        verifyNoInteractions(jwtService);

        SessionManageBean updated = mapper.readValue(json.getValue(), SessionManageBean.class);
        assertEquals("S001", updated.getSessionId());
        assertEquals("R002", updated.getRefreshId());
        assertEquals("A002", updated.getAccessId());
        assertEquals(loginTime, updated.getLoginTime());
        assertEquals("pc-1", updated.getDeviceId());
        assertEquals("办公室电脑", updated.getDeviceName());
        assertTrue(updated.getLastRefreshTime() >= now);

        // 模拟 Redis 已保存新记录，再用旧刷新令牌尝试第二次续签。
        when(hash.hGet(KEY, FIELD)).thenReturn(json.getValue());
        assertThrows(BadCredentialsException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", "R003", "A003", newExpiry));
        verify(connection, times(1)).exec();
        verify(connection).unwatch();

        HashOperations<String, String, String> sessions = mock();
        when(redis.<String, String>opsForHash()).thenReturn(sessions);
        when(sessions.get("user:login:1001", "SingleSessionPolicy"))
                .thenReturn(new String(json.getValue(), StandardCharsets.UTF_8));
        assertThrows(BadCredentialsException.class, () -> policy.validateOneSession(1001L, "S001", "A001"));
        assertDoesNotThrow(() -> policy.validateOneSession(1001L, "S001", "A002"));
    }

    @Test
    void expiryCannotExceedTheOriginalSessionDeadline() {
        long loginTime = now - Duration.ofDays(29).toMillis();
        givenSession(loginTime);
        policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", newExpiry);
        verify(hash).hpExpireAt(KEY, loginTime + MAX_LIFETIME.toMillis(), FIELD);
    }

    @Test
    void expiredSessionCannotBeExtended() {
        givenSession(now - MAX_LIFETIME.toMillis());
        assertThrows(BadCredentialsException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", newExpiry));
        verify(connection).unwatch();
        verify(connection, never()).multi();
    }

    @Test
    void missingSessionCannotBeRecreated() {
        assertThrows(BadCredentialsException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", newExpiry));
        verify(connection).unwatch();
        verify(connection, never()).multi();
    }

    @Test
    void anotherLoginReplacedTheSession() {
        givenSession(now);
        assertThrows(BadCredentialsException.class,
                () -> policy.updateOneSession(1001L, "S000", "R001", "R002", "A002", newExpiry));
        verify(connection).unwatch();
        verify(connection, never()).multi();
    }

    @ParameterizedTest
    @CsvSource({"R001,A002", "R002,A001", "R002,R002", "A001,R001", ",A002", "R002,"})
    void bothNewIdsAreRequired(String refreshId, String accessId) {
        givenSession(now);
        assertThrows(IllegalArgumentException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", refreshId, accessId, newExpiry));
        verify(connection, never()).multi();
    }

    @Test
    void expiredNewRefreshTokenCannotDeleteTheCurrentSession() {
        givenSession(now);
        assertThrows(BadCredentialsException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", now - 1));
        verify(connection).unwatch();
        verify(connection, never()).multi();
    }

    @Test
    void failedEnqueueDiscardsTheTransactionAndPreservesBothErrors() {
        givenSession(now);
        var enqueueFailure = new IllegalStateException("过期命令入队失败");
        var cleanupFailure = new IllegalStateException("清理失败");
        when(hash.hpExpireAt(KEY, newExpiry, FIELD)).thenThrow(enqueueFailure);
        doThrow(cleanupFailure).when(connection).discard();

        var thrown = assertThrows(IllegalStateException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", newExpiry));
        assertSame(enqueueFailure, thrown);
        assertSame(cleanupFailure, thrown.getSuppressed()[0]);
        verify(connection, never()).exec();
    }

    @Test
    void concurrentChangeAbortsExecWithoutRetrying() {
        givenSession(now);
        when(connection.exec()).thenReturn(null);
        assertThrows(BadCredentialsException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", newExpiry));
        verify(connection).exec();
    }

    @Test
    void expiryFailureIsNotASuccessfulRefresh() {
        givenSession(now);
        when(connection.exec()).thenReturn(List.of(false, List.of(-2L)));
        assertThrows(IllegalStateException.class,
                () -> policy.updateOneSession(1001L, "S001", "R001", "R002", "A002", newExpiry));
    }
}
