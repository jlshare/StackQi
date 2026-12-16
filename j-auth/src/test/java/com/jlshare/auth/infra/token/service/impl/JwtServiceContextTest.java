package com.jlshare.auth.infra.token.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.security.filter.JwtAuthenticationWithRedisFilter;
import com.jlshare.auth.infra.token.bean.DeviceType;
import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.config.AuthConfig;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.rbac.service.ISysUserService;
import com.jlshare.auth.rbac.vo.UserAllRoleAndPermission;
import com.jlshare.auth.session.bean.SessionBean;
import com.jlshare.auth.session.bean.SessionManageBean;
import com.jlshare.auth.session.config.SessionProperties;
import com.jlshare.auth.session.service.LoginSessionService;
import com.jlshare.auth.session.service.impl.SingleSessionPolicy;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = {AuthConfig.class, SessionProperties.class}, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class JwtServiceContextTest {

    private static final String TEST_KEY = Base64.getEncoder()
            .encodeToString(Jwts.SIG.HS256.key().build().getEncoded());

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtTokenConfig jwtTokenConfig;

    @Autowired
    private SessionProperties sessionProperties;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.secret-base64", () -> TEST_KEY);
    }

    @Test
    void springWiresServiceWithConfiguredTokenLifetime() {
        String accessToken = jwtService.issueAccessToken("user-001", "access-001", "S001", DeviceType.MOBILE);
        String refreshToken = jwtService.issueRefreshToken("user-001", "refresh-001", "S001", DeviceType.MOBILE);
        TokenContext access = jwtService.verifyAccessToken(accessToken);
        TokenContext refresh = jwtService.verifyRefreshToken(refreshToken);

        assertEquals("access-001", access.getTokenId());
        assertEquals("refresh-001", refresh.getTokenId());
        assertEquals("S001", access.getSessionId());
        assertEquals("S001", refresh.getSessionId());
        assertEquals(DeviceType.MOBILE, access.getDeviceType());
        assertEquals(DeviceType.MOBILE, refresh.getDeviceType());
        assertEquals("user-001", access.getSubject());
        assertEquals("user-001", refresh.getSubject());
        assertEquals(jwtTokenConfig.getAccessTokenTtl().toSeconds() * 1_000L,
                access.getExpiresAt() - access.getIssuedAt());
        assertEquals(jwtTokenConfig.getRefreshTokenTtl().toSeconds() * 1_000L,
                refresh.getExpiresAt() - refresh.getIssuedAt());
    }

    @Test
    void loginSharesSessionAcrossTokensAndCreatesANewIdOnNextLogin() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        RedisConnection connection = mock(RedisConnection.class, RETURNS_DEEP_STUBS);
        doAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            return callback.doInRedis(connection);
        }).when(redis).execute(ArgumentMatchers.<RedisCallback<List<Object>>>any());
        when(connection.exec()).thenReturn(List.of(true, List.of(1L)))
                .thenReturn(List.of(false, List.of(1L)))
                .thenReturn(List.of(false, List.of(-2L)));
        ObjectMapper mapper = new ObjectMapper();
        JwtService signingService = spy(jwtService);
        SingleSessionPolicy policy = new SingleSessionPolicy(redis, signingService, jwtTokenConfig, mapper,
                sessionProperties.getMaxSessionLifetime());

        long beforeLogin = System.currentTimeMillis();
        SessionBean first = policy.createLoginSession(1001L, DeviceType.PC, "browser-A", "办公室电脑");
        verify(signingService, never()).verifyAccessToken(ArgumentMatchers.any());
        verify(signingService, never()).verifyRefreshToken(ArgumentMatchers.any());

        TokenContext access = jwtService.verifyAccessToken(first.getAccessToken());
        TokenContext refresh = jwtService.verifyRefreshToken(first.getRefreshToken());
        assertEquals(access.getIssuedAt(), refresh.getIssuedAt());
        assertEquals(first.getSessionId(), access.getSessionId());
        assertEquals("Bearer", first.getTokenType());
        assertEquals(access.getExpiresAt(), first.getAccessTokenExpiresAt());
        assertEquals(refresh.getExpiresAt(), first.getRefreshTokenExpiresAt());
        assertEquals(access.getSessionId(), refresh.getSessionId());
        assertNotEquals(access.getTokenId(), refresh.getTokenId());
        assertEquals(DeviceType.PC, access.getDeviceType());
        assertEquals(DeviceType.PC, refresh.getDeviceType());

        byte[] key = "user:login:1001".getBytes(StandardCharsets.UTF_8);
        assertEquals("SingleSessionPolicy", policy.getLoginPolicy());
        assertEquals("SSP", policy.getSimpleLoginPolicyName());
        byte[] field = "SSP".getBytes(StandardCharsets.UTF_8);
        ArgumentCaptor<byte[]> json = ArgumentCaptor.forClass(byte[].class);
        verify(connection).multi();
        verify(connection.hashCommands()).hSet(eq(key), eq(field), json.capture());
        verify(connection.hashCommands()).hpExpireAt(key, refresh.getExpiresAt(), field);
        SessionManageBean stored = mapper.readValue(json.getValue(), SessionManageBean.class);
        assertEquals(access.getSessionId(), stored.getSessionId());
        assertEquals(access.getTokenId(), stored.getAccessId());
        assertEquals(refresh.getTokenId(), stored.getRefreshId());
        assertEquals(DeviceType.PC, stored.getDeviceType());
        assertEquals("browser-A", stored.getDeviceId());
        assertEquals("办公室电脑", stored.getDeviceName());
        assertTrue(stored.getLoginTime() >= beforeLogin && stored.getLoginTime() <= System.currentTimeMillis());
        assertEquals(stored.getLoginTime() / 1_000L * 1_000L, access.getIssuedAt());
        assertNull(stored.getLastRefreshTime());

        SessionBean second = policy.createLoginSession(1001L, DeviceType.PC, null, null);
        assertNotEquals(access.getSessionId(), jwtService.verifyAccessToken(second.getAccessToken()).getSessionId());
        assertThrows(IllegalStateException.class,
                () -> policy.createLoginSession(1001L, DeviceType.MOBILE, null, null));
    }

    @Test
    void authenticationFilterRejectsRefreshTokenBeforeLookingUpUser() throws Exception {
        LoginSessionService sessions = mock(LoginSessionService.class);
        ISysUserService users = mock(ISysUserService.class);
        FilterChain chain = mock(FilterChain.class);
        var filter = new JwtAuthenticationWithRedisFilter(new ObjectMapper(), jwtService, sessions, users);
        var request = new MockHttpServletRequest();
        String refresh = jwtService.issueRefreshToken("1001", "refresh-001", "S001", DeviceType.PC);
        request.addHeader("Authorization", "Bearer " + refresh);
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        verifyNoInteractions(sessions, users, chain);
    }

    @Test
    void filterChecksTheVerifiedAccessTokenAgainstRedisBeforeLoadingPermissions() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        HashOperations<String, String, String> hash = mock();
        when(redis.<String, String>opsForHash()).thenReturn(hash);
        when(hash.get("user:login:1001", "SSP"))
                .thenReturn("{\"sessionId\":\"S001\",\"accessId\":\"A001\"}");
        ObjectMapper mapper = new ObjectMapper();
        var sessions = new SingleSessionPolicy(redis, jwtService, jwtTokenConfig, mapper,
                sessionProperties.getMaxSessionLifetime());
        ISysUserService users = mock(ISysUserService.class);
        when(users.getUserAllRoleAndPermission(1001L)).thenReturn(new UserAllRoleAndPermission());
        FilterChain chain = mock(FilterChain.class);
        var filter = new JwtAuthenticationWithRedisFilter(mapper, jwtService, sessions, users);

        // 两枚 JWT 的签名都有效，但 Redis 只承认本次会话最新的 A001。
        var oldRequest = accessRequest("A000");
        var denied = new MockHttpServletResponse();
        filter.doFilter(oldRequest, denied, chain);
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, denied.getStatus());
        verifyNoInteractions(users, chain);

        var currentRequest = accessRequest("A001");
        var accepted = new MockHttpServletResponse();
        try {
            filter.doFilter(currentRequest, accepted, chain);
            verify(users).getUserAllRoleAndPermission(1001L);
            verify(chain).doFilter(currentRequest, accepted);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void unavailableRedisStopsTheRequestWithoutReportingInvalidCredentials() throws Exception {
        LoginSessionService sessions = mock(LoginSessionService.class);
        doThrow(new RedisConnectionFailureException("Redis unavailable"))
                .when(sessions).validateOneSession(1001L, "S001", "A001");
        ISysUserService users = mock(ISysUserService.class);
        FilterChain chain = mock(FilterChain.class);
        var filter = new JwtAuthenticationWithRedisFilter(new ObjectMapper(), jwtService, sessions, users);
        var response = new MockHttpServletResponse();

        filter.doFilter(accessRequest("A001"), response, chain);

        assertEquals(HttpServletResponse.SC_SERVICE_UNAVAILABLE, response.getStatus());
        verifyNoInteractions(users, chain);
    }

    private MockHttpServletRequest accessRequest(String accessId) {
        String token = jwtService.issueAccessToken("1001", accessId, "S001", DeviceType.PC);
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
