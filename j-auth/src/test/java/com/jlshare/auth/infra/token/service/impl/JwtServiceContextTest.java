package com.jlshare.auth.infra.token.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.security.filter.JwtAuthenticationWithRedisFilter;
import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.config.AuthConfig;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.rbac.service.ISysUserService;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest(classes = AuthConfig.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class JwtServiceContextTest {

    private static final String TEST_KEY = Base64.getEncoder()
            .encodeToString(Jwts.SIG.HS256.key().build().getEncoded());

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtTokenConfig jwtTokenConfig;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.secret-base64", () -> TEST_KEY);
    }

    @Test
    void springWiresServiceWithConfiguredTokenLifetime() {
        String accessToken = jwtService.issueAccessToken("user-001", "access-001");
        String refreshToken = jwtService.issueRefreshToken("user-001", "refresh-001");
        TokenContext access = jwtService.verifyAccessToken(accessToken);
        TokenContext refresh = jwtService.verifyRefreshToken(refreshToken);

        assertEquals("access-001", access.getTokenId());
        assertEquals("refresh-001", refresh.getTokenId());
        assertEquals("user-001", access.getSubject());
        assertEquals("user-001", refresh.getSubject());
        assertEquals(jwtTokenConfig.getAccessTokenTtl().toSeconds() * 1_000L,
                access.getExpiresAt() - access.getIssuedAt());
        assertEquals(jwtTokenConfig.getRefreshTokenTtl().toSeconds() * 1_000L,
                refresh.getExpiresAt() - refresh.getIssuedAt());
    }

    @Test
    void authenticationFilterRejectsRefreshTokenBeforeLookingUpUser() throws Exception {
        ISysUserService users = mock(ISysUserService.class);
        FilterChain chain = mock(FilterChain.class);
        var filter = new JwtAuthenticationWithRedisFilter(new ObjectMapper(), jwtService, users);
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.issueRefreshToken("1001", "refresh-001"));
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        verifyNoInteractions(users, chain);
    }
}
