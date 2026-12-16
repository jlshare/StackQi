package com.jlshare.auth.infra.token.service.impl;

import com.jlshare.auth.infra.token.bean.DeviceType;
import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

public class JwtServiceImpl implements JwtService {

    private static final String TOKEN_TYPE = "token_type";
    private static final String SESSION_ID = "sid";
    private static final String DEVICE_TYPE = "device_type";
    private static final String ACCESS = "access";
    private static final String REFRESH = "refresh";

    private final JwtTokenConfig jwtTokenConfig;
    private final SecretKey jwtSigningKey;
    private final JwtParser jwtParser;

    public JwtServiceImpl(JwtTokenConfig jwtTokenConfig, SecretKey jwtSigningKey, JwtParser jwtParser) {
        this.jwtTokenConfig = jwtTokenConfig;
        this.jwtSigningKey = jwtSigningKey;
        this.jwtParser = jwtParser;
    }

    @Override
    public String issueAccessToken(String subject, String tokenId, String sessionId, DeviceType deviceType, Instant issuedAt) {
        return issue(subject, tokenId, sessionId, deviceType, ACCESS, issuedAt, jwtTokenConfig.accessTokenExpiresAt(issuedAt));
    }

    @Override
    public String issueRefreshToken(String subject, String tokenId, String sessionId, DeviceType deviceType, Instant issuedAt) {
        return issue(subject, tokenId, sessionId, deviceType, REFRESH, issuedAt, jwtTokenConfig.refreshTokenExpiresAt(issuedAt));
    }

    private String issue(String subject, String tokenId, String sessionId, DeviceType deviceType,
                         String tokenType, Instant issuedAt, Instant expiresAt) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject must not be blank");
        }
        if (tokenId == null || tokenId.isBlank()) {
            throw new IllegalArgumentException("tokenId must not be blank");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }
        if (deviceType == null) {
            throw new IllegalArgumentException("deviceType must not be null");
        }

        return Jwts.builder()
                .issuer(jwtTokenConfig.getIssuer())
                .audience().add(jwtTokenConfig.getAudience()).and()
                .subject(subject)
                .claim(TOKEN_TYPE, tokenType)
                .claim(SESSION_ID, sessionId)
                .claim(DEVICE_TYPE, deviceType.name())
                .id(tokenId)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(jwtSigningKey, Jwts.SIG.HS256)
                .compact();
    }

    @Override
    public TokenContext verifyAccessToken(String accessToken) {
        return verify(accessToken, ACCESS);
    }

    @Override
    public TokenContext verifyRefreshToken(String refreshToken) {
        return verify(refreshToken, REFRESH);
    }

    private TokenContext verify(String jwtToken, String expectedType) {
        Claims claims = jwtParser.parseSignedClaims(jwtToken).getPayload();
        if (!expectedType.equals(claims.get(TOKEN_TYPE))) {
            throw new UnsupportedJwtException("Expected a JWT of type " + expectedType);
        }

        String tokenId = claims.getId();
        String subject = claims.getSubject();
        Date issuedAt = claims.getIssuedAt();
        Date expiresAt = claims.getExpiration();

        if (tokenId == null || tokenId.isBlank() || subject == null || subject.isBlank()
                || issuedAt == null || expiresAt == null || !expiresAt.after(issuedAt)) {
            throw new MalformedJwtException("JWT must contain jti, sub, iat, and exp with a positive lifetime");
        }

        if (!(claims.get(SESSION_ID) instanceof String sessionId) || sessionId.isBlank()) {
            throw new MalformedJwtException("JWT must contain a non-blank sid");
        }
        if (!(claims.get(DEVICE_TYPE) instanceof String deviceName)) {
            throw new MalformedJwtException("JWT must contain a device_type string");
        }
        DeviceType deviceType;
        try {
            deviceType = DeviceType.valueOf(deviceName);
        } catch (IllegalArgumentException ex) {
            throw new MalformedJwtException("Unsupported device_type", ex);
        }

        return new TokenContext(tokenId, subject, sessionId, deviceType, issuedAt.getTime(), expiresAt.getTime());
    }

}
