package com.jlshare.auth.session.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SingleSessionPolicyTest {

    private static final String KEY = "user:login:1001";
    private static final String FIELD = "SingleSessionPolicy";
    private static final String SESSION = """
            {"sessionId":"S001","accessId":"A001","refreshId":"R001","deviceType":"PC"}
            """;

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private HashOperations<String, String, String> hash;

    private SingleSessionPolicy policy;

    @BeforeEach
    void setUp() {
        when(redis.<String, String>opsForHash()).thenReturn(hash);
        policy = new SingleSessionPolicy(redis, mock(JwtService.class), new JwtTokenConfig(), new ObjectMapper(),
                Duration.ofDays(30));
    }

    @Test
    void currentAccessTokenNeedsOnlyOneHashRead() {
        when(hash.get(KEY, FIELD)).thenReturn(SESSION);

        assertDoesNotThrow(() -> policy.validateOneSession(1001L, "S001", "A001"));

        verify(hash).get(KEY, FIELD);
        verifyNoMoreInteractions(hash);
    }

    @Test
    void expiredOrDeletedSessionIsRejected() {
        when(hash.get(KEY, FIELD)).thenReturn(null);

        assertThrows(BadCredentialsException.class,
                () -> policy.validateOneSession(1001L, "S001", "A001"));
    }

    @Test
    void differentSessionIsRejectedEvenWhenAccessIdMatches() {
        when(hash.get(KEY, FIELD)).thenReturn(SESSION);

        assertThrows(BadCredentialsException.class,
                () -> policy.validateOneSession(1001L, "S000", "A001"));
    }

    @Test
    void oldAccessTokenIsRejectedAfterRotationWithinTheSameSession() {
        when(hash.get(KEY, FIELD)).thenReturn(SESSION);

        assertThrows(BadCredentialsException.class,
                () -> policy.validateOneSession(1001L, "S001", "A000"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-json", "null", "{}", "{\"sessionId\":\"S001\"}"})
    void unreadableSessionIsAStorageError(String json) {
        when(hash.get(KEY, FIELD)).thenReturn(json);

        assertThrows(DataRetrievalFailureException.class,
                () -> policy.validateOneSession(1001L, "S001", "A001"));
    }
}
