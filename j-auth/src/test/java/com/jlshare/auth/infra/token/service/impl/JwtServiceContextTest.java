package com.jlshare.auth.infra.token.service.impl;

import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.config.AuthConfig;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(classes = AuthConfig.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class JwtServiceContextTest {

    private static final String TEST_KEY = Base64.getEncoder()
            .encodeToString(Jwts.SIG.HS256.key().build().getEncoded());

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtTokenConfig jwtTokenConfig;

    //@DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.secret-base64", () -> TEST_KEY);
    }

    @Test
    void springWiresServiceWithConfiguredTokenLifetime() {
        String token = jwtService.issue("user-001");
        TokenContext context = jwtService.verify(token);

        System.out.println(token);

        System.out.println(context.getExpiresAt());
        System.out.println(context.getIssuedAt());
        System.out.println(context.getExpiresAt() - context.getIssuedAt());


        assertEquals("user-001", context.getSubject());
        assertEquals(jwtTokenConfig.getAccessTokenTtl().getSeconds() * 1_000L,
                context.getExpiresAt() - context.getIssuedAt());

    }
}
