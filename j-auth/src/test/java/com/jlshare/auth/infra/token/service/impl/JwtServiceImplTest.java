package com.jlshare.auth.infra.token.service.impl;

import com.jlshare.auth.infra.token.bean.DeviceType;
import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.config.AuthConfig;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceImplTest {

    private static final String ISSUER = "test-issuer";
    private static final String AUDIENCE = "test-api";
    private static final String SUBJECT = "user-001";
    private static final String TOKEN_ID = "test-token-id";
    private static final String SESSION_ID = "session-001";
    private static final Duration TOKEN_TTL = Duration.ofMinutes(15);
    private static final Duration REFRESH_TTL = Duration.ofDays(3);

    private SecretKey signingKey;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        signingKey = Jwts.SIG.HS256.key().build();
        String secretBase64 = Base64.getEncoder().encodeToString(signingKey.getEncoded());

        JwtTokenConfig config = new JwtTokenConfig();
        config.setIssuer(ISSUER);
        config.setAudience(AUDIENCE);
        config.setAccessTokenTtl(TOKEN_TTL);
        config.setRefreshTokenTtl(REFRESH_TTL);
        config.validate();

        AuthConfig authConfig = new AuthConfig(config, secretBase64);
        jwtService = authConfig.jwtService(authConfig.jwtParser());
    }

    @Test
    void issueCreatesSignedTokensWithSeparateTypesAndLifetimes() {
        String access = jwtService.issueAccessToken(SUBJECT, "access-001", SESSION_ID, DeviceType.PC);
        String refresh = jwtService.issueRefreshToken(SUBJECT, "refresh-001", SESSION_ID, DeviceType.PC);
        assertSignedClaims(access, "access-001", "access", TOKEN_TTL);
        assertSignedClaims(refresh, "refresh-001", "refresh", REFRESH_TTL);
    }

    private void assertSignedClaims(String token, String tokenId, String type, Duration ttl) {
        Jws<Claims> signed = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token);
        Claims claims = signed.getPayload();

        assertEquals("HS256", signed.getHeader().getAlgorithm());
        assertEquals(ISSUER, claims.getIssuer());
        assertEquals(Set.of(AUDIENCE), claims.getAudience());
        assertEquals(SUBJECT, claims.getSubject());
        assertEquals(tokenId, claims.getId());
        assertEquals(SESSION_ID, claims.get("sid"));
        assertEquals("PC", claims.get("device_type"));
        assertEquals(type, claims.get("token_type"));
        assertEquals(ttl.toMillis(), claims.getExpiration().getTime() - claims.getIssuedAt().getTime());
    }

    @Test
    void issueRejectsBlankSubject() {
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueAccessToken(" ", TOKEN_ID, SESSION_ID, DeviceType.PC));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueRefreshToken(" ", TOKEN_ID, SESSION_ID, DeviceType.PC));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void issueRejectsMissingOrBlankTokenId(String tokenId) {
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueAccessToken(SUBJECT, tokenId, SESSION_ID, DeviceType.PC));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueRefreshToken(SUBJECT, tokenId, SESSION_ID, DeviceType.PC));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void issueRejectsMissingOrBlankSessionId(String sessionId) {
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueAccessToken(SUBJECT, TOKEN_ID, sessionId, DeviceType.PC));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueRefreshToken(SUBJECT, TOKEN_ID, sessionId, DeviceType.PC));
    }

    @Test
    void issueRejectsMissingDeviceType() {
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueAccessToken(SUBJECT, TOKEN_ID, SESSION_ID, null));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.issueRefreshToken(SUBJECT, TOKEN_ID, SESSION_ID, null));
    }

    @Test
    void accessAndRefreshTokensCannotBeExchanged() {
        String access = jwtService.issueAccessToken(SUBJECT, "access-001", SESSION_ID, DeviceType.PC);
        String refresh = jwtService.issueRefreshToken(SUBJECT, "refresh-001", SESSION_ID, DeviceType.PC);
        assertThrows(UnsupportedJwtException.class, () -> jwtService.verifyAccessToken(refresh));
        assertThrows(UnsupportedJwtException.class, () -> jwtService.verifyRefreshToken(access));
    }

    @Test
    void rejectsMissingOrSubsecondRefreshLifetime() {
        JwtTokenConfig config = new JwtTokenConfig();
        config.setIssuer(ISSUER);
        config.setAudience(AUDIENCE);
        config.setAccessTokenTtl(TOKEN_TTL);
        assertThrows(IllegalStateException.class, config::validate);
        config.setRefreshTokenTtl(Duration.ofMillis(999));
        assertThrows(IllegalStateException.class, config::validate);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"unknown"})
    void bothVerifiersRejectMissingOrUnknownType(String type) {
        Instant now = Instant.now();
        String token = signToken(signingKey, now, now.plus(TOKEN_TTL), type);

        assertThrows(UnsupportedJwtException.class, () -> jwtService.verifyAccessToken(token));
        assertThrows(UnsupportedJwtException.class, () -> jwtService.verifyRefreshToken(token));
    }

    @ParameterizedTest
    @CsvSource({",PC", "'   ',PC", "S001,", "S001,UNKNOWN"})
    void bothVerifiersRejectInvalidSessionClaims(String sessionId, String deviceType) {
        Instant now = Instant.now();
        String access = signToken(signingKey, now, now.plus(TOKEN_TTL), "access", sessionId, deviceType);
        String refresh = signToken(signingKey, now, now.plus(REFRESH_TTL), "refresh", sessionId, deviceType);

        assertThrows(MalformedJwtException.class, () -> jwtService.verifyAccessToken(access));
        assertThrows(MalformedJwtException.class, () -> jwtService.verifyRefreshToken(refresh));
    }

    @Test
    void verifyAccessTokenReturnsSignedClaims() {
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(TOKEN_TTL);
        String token = signToken(signingKey, issuedAt, expiresAt, "access");

        TokenContext context = jwtService.verifyAccessToken(token);

        assertEquals(TOKEN_ID, context.getTokenId());
        assertEquals(SESSION_ID, context.getSessionId());
        assertEquals(DeviceType.PC, context.getDeviceType());
        assertEquals(SUBJECT, context.getSubject());
        assertEquals(issuedAt.toEpochMilli(), context.getIssuedAt());
        assertEquals(expiresAt.toEpochMilli(), context.getExpiresAt());
    }

    @Test
    void verifyRejectsExpiredToken() {
        Instant now = Instant.now();
        String token = signToken(signingKey, now.minusSeconds(120), now.minusSeconds(60), "access");

        assertThrows(ExpiredJwtException.class, () -> jwtService.verifyAccessToken(token));
        assertThrows(ExpiredJwtException.class, () -> jwtService.verifyRefreshToken(token));
    }

    @Test
    void verifyRejectsTokenSignedWithAnotherKey() {
        SecretKey differentKey = Jwts.SIG.HS256.key().build();
        Instant issuedAt = Instant.now();
        String token = signToken(differentKey, issuedAt, issuedAt.plus(TOKEN_TTL), "access");

        assertThrows(SignatureException.class, () -> jwtService.verifyAccessToken(token));
        assertThrows(SignatureException.class, () -> jwtService.verifyRefreshToken(token));
    }

    @Test
    void verifyRejectsMalformedToken() {
        assertThrows(MalformedJwtException.class, () -> jwtService.verifyAccessToken("not-a-jwt"));
        assertThrows(MalformedJwtException.class, () -> jwtService.verifyRefreshToken("not-a-jwt"));
    }

    private String signToken(SecretKey key, Instant issuedAt, Instant expiresAt, String type) {
        return signToken(key, issuedAt, expiresAt, type, SESSION_ID, "PC");
    }

    private String signToken(SecretKey key, Instant issuedAt, Instant expiresAt, String type,
                             String sessionId, String deviceType) {
        return Jwts.builder()
                .issuer(ISSUER)
                .audience().add(AUDIENCE).and()
                .subject(SUBJECT)
                .claim("token_type", type)
                .claim("sid", sessionId)
                .claim("device_type", deviceType)
                .id(TOKEN_ID)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    @Test
    void signfixName(){

        String love = "我喜欢黄奕蓉";
        byte[] loveBytes = love.getBytes(StandardCharsets.UTF_8);
        System.out.println(loveBytes.length);
        //地址
        System.out.println(loveBytes);
        System.out.println(Arrays.toString(loveBytes));

        String s = new String(loveBytes);
        System.out.println(s);


        SecretKey build = Jwts.SIG.HS256.key().build();
        byte[] encoded = build.getEncoded();
        System.out.println(encoded.length);
        System.out.println(Arrays.toString(encoded));
        String s1 = new String(encoded,StandardCharsets.UTF_8);


        System.out.println(s1);


        //String base64SK = Base64.getEncoder().encodeToString((build.toString() + a).getBytes(StandardCharsets.UTF_8));

        //System.out.println(base64SK);


        byte[] bytes = Arrays.copyOf(encoded, loveBytes.length + encoded.length);

        System.arraycopy(loveBytes,0,bytes,encoded.length,loveBytes.length);

        String base64SK = Base64.getEncoder().encodeToString(bytes);
        System.out.println(base64SK);
        System.out.println(base64SK.length());


    }


}
