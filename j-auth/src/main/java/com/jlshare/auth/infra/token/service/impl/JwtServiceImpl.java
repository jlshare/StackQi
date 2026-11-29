package com.jlshare.auth.infra.token.service.impl;

import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.config.AuthConfig;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import io.jsonwebtoken.Jwts;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Set;
import java.util.UUID;

public class JwtServiceImpl implements JwtService {

    private final JwtTokenConfig jwtTokenConfig;

    private final SecretKey jwtSigningKey;

    public JwtServiceImpl(JwtTokenConfig jwtTokenConfig, SecretKey jwtSigningKey) {
        this.jwtTokenConfig = jwtTokenConfig;
        this.jwtSigningKey = jwtSigningKey;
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
        return null;
    }
}
