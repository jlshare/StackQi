package com.jlshare.auth.infra.token.service.impl;

import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class JwtServiceImpl implements JwtService {

    private final JwtTokenConfig jwtTokenConfig;
    private final SecretKey jwtSigningKey;
    private final JwtParser jwtParser;

    public JwtServiceImpl(JwtTokenConfig jwtTokenConfig, SecretKey jwtSigningKey, JwtParser jwtParser) {
        this.jwtTokenConfig = jwtTokenConfig;
        this.jwtSigningKey = jwtSigningKey;
        this.jwtParser = jwtParser;
    }

    @Override
    public String issue(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject must not be blank");
        }

        String tokenId = UUID.randomUUID().toString();
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(jwtTokenConfig.getAccessTokenTtl()).truncatedTo(ChronoUnit.SECONDS);

        return Jwts.builder()
                .issuer(jwtTokenConfig.getIssuer())
                .audience().add(jwtTokenConfig.getAudience()).and()
                .subject(subject)
                .id(tokenId)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(jwtSigningKey, Jwts.SIG.HS256)
                .compact();
    }

    @Override
    public TokenContext verify(String jwtToken) {
        //验签、防篡改、解析
        Claims claims = jwtParser.parseSignedClaims(jwtToken).getPayload();
        String tokenId = claims.getId();
        String subject = claims.getSubject();
        Date issuedAt = claims.getIssuedAt();
        Date expiresAt = claims.getExpiration();

        if (tokenId == null || tokenId.isBlank() || subject == null || subject.isBlank()
                || issuedAt == null || expiresAt == null || !expiresAt.after(issuedAt)) {
            throw new MalformedJwtException("JWT must contain jti, sub, iat, and exp with a positive lifetime");
        }

        return new TokenContext(tokenId, subject, issuedAt.getTime(), expiresAt.getTime(), null);
    }

    private Set<String> readRoles(Claims claims) {
        Object rolesClaim = claims.get("roles");
        if (rolesClaim == null) {
            return Set.of();
        }
        if (!(rolesClaim instanceof List<?>)) {
            throw new MalformedJwtException("JWT roles must be an array of strings");
        }

        Set<String> roles = new HashSet<>();
        for (Object role : (List<?>) rolesClaim) {
            if (!(role instanceof String)) {
                throw new MalformedJwtException("JWT roles must be an array of strings");
            }
            roles.add((String) role);
        }
        return roles;
    }
}
