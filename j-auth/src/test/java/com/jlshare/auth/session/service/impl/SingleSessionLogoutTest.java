package com.jlshare.auth.session.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentMatchers;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisHashCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SingleSessionLogoutTest {
    private static final byte[] KEY = "user:login:1001".getBytes(StandardCharsets.UTF_8);
    private static final byte[] FIELD = "SSP".getBytes(StandardCharsets.UTF_8);

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final RedisConnection connection = mock(RedisConnection.class);
    private final RedisHashCommands hash = mock(RedisHashCommands.class);
    private final SingleSessionPolicy policy = new SingleSessionPolicy(redis, mock(JwtService.class),
            new JwtTokenConfig(), new ObjectMapper(), Duration.ofDays(30));

    @BeforeEach
    void setUp() {
        doAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            return callback.doInRedis(connection);
        }).when(redis).execute(ArgumentMatchers.<RedisCallback<Boolean>>any());
        when(connection.hashCommands()).thenReturn(hash);
    }

    private byte[] session(String sid, String accessId) {
        return """
                {"sessionId":"%s","accessId":"%s"}
                """.formatted(sid, accessId).getBytes(StandardCharsets.UTF_8);
    }

    @ParameterizedTest
    @ValueSource(longs = {1L, 0L})
    void deleteOnlyTheMatchedFieldAfterCheckingItsSid(long deleted) {
        when(hash.hGet(KEY, FIELD)).thenReturn(session("S001", "A001"));
        when(connection.exec()).thenReturn(List.of(deleted));

        policy.removeOneSession(1001L, "S001");

        var order = inOrder(connection, hash);
        order.verify(connection).watch(KEY);
        order.verify(hash).hGet(KEY, FIELD);
        order.verify(connection).multi();
        order.verify(hash).hDel(KEY, FIELD);
        order.verify(connection).exec();
        verify(redis, never()).opsForHash();
        verify(connection, never()).unwatch();
    }

    @Test
    void missingOrReplacedSessionNeedsNoDelete() {
        when(hash.hGet(KEY, FIELD)).thenReturn(null).thenReturn(session("S002", "A002"));

        policy.removeOneSession(1001L, "S001");
        policy.removeOneSession(1001L, "S001");

        verify(connection, times(2)).unwatch();
        verify(connection, never()).multi();
        verify(hash, never()).hDel(KEY, FIELD);
    }

    @Test
    void newLoginBetweenReadAndExecSurvivesTheRetry() {
        when(hash.hGet(KEY, FIELD)).thenReturn(session("S001", "A001"), session("S002", "A002"));
        when(connection.exec()).thenReturn(null);

        policy.removeOneSession(1001L, "S001");

        // 第一次删除只入队，EXEC 发生冲突。第二次读取发现新 sid，不再排队删除。
        verify(connection, times(2)).watch(KEY);
        verify(hash, times(2)).hGet(KEY, FIELD);
        verify(hash).hDel(KEY, FIELD);
        verify(connection).exec();
        verify(connection).unwatch();
    }

    @Test
    void refreshKeepsTheSameSidSoLogoutCanStillComplete() {
        when(hash.hGet(KEY, FIELD)).thenReturn(session("S001", "A001"), session("S001", "A002"));
        when(connection.exec()).thenReturn(List.of()).thenReturn(List.of(1L));

        policy.removeOneSession(1001L, "S001");

        verify(connection, times(2)).watch(KEY);
        verify(hash, times(2)).hGet(KEY, FIELD);
        verify(connection, times(2)).exec();
    }

    @Test
    void repeatedConflictsDoNotLoopForever() {
        when(hash.hGet(KEY, FIELD)).thenReturn(session("S001", "A001"));
        when(connection.exec()).thenReturn(null);

        assertThrows(OptimisticLockingFailureException.class, () -> policy.removeOneSession(1001L, "S001"));
        verify(connection, times(3)).exec();
    }

    @Test
    void malformedSessionCancelsWatchAndDoesNotDelete() {
        when(hash.hGet(KEY, FIELD)).thenReturn("not-json".getBytes(StandardCharsets.UTF_8));
        assertThrows(DataRetrievalFailureException.class, () -> policy.removeOneSession(1001L, "S001"));
        verify(connection).unwatch();
        verify(connection, never()).multi();
    }

    @Test
    void failedEnqueueDiscardsInsteadOfExecuting() {
        when(hash.hGet(KEY, FIELD)).thenReturn(session("S001", "A001"));
        var failure = new IllegalStateException("入队失败");
        when(hash.hDel(KEY, FIELD)).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class, () -> policy.removeOneSession(1001L, "S001")));
        verify(connection).discard();
        verify(connection, never()).exec();
    }

    @Test
    void failedExecIsNotRetriedAsAWatchConflict() {
        when(hash.hGet(KEY, FIELD)).thenReturn(session("S001", "A001"));
        when(connection.exec()).thenThrow(new RedisConnectionFailureException("连接中断"));

        assertThrows(RedisConnectionFailureException.class, () -> policy.removeOneSession(1001L, "S001"));
        verify(connection).exec();
        verify(connection, never()).discard();
    }

    @Test
    void nestedListIsNotAnHdelReply() {
        when(hash.hGet(KEY, FIELD)).thenReturn(session("S001", "A001"));
        when(connection.exec()).thenReturn(List.of(List.of(1L)));

        assertThrows(IllegalStateException.class, () -> policy.removeOneSession(1001L, "S001"));
    }

    @Test
    void missingIdentityIsRejectedBeforeRedisAccess() {
        assertThrows(IllegalArgumentException.class, () -> policy.removeOneSession(null, "S001"));
        assertThrows(IllegalArgumentException.class, () -> policy.removeOneSession(1001L, " "));
        verifyNoInteractions(redis);
    }
}
