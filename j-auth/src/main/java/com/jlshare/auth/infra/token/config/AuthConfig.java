package com.jlshare.auth.infra.token.config;

import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.infra.token.service.impl.JwtServiceImpl;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.JwtParserBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.crypto.SecretKey;
import java.util.Base64;

@Configuration
@EnableConfigurationProperties(JwtTokenConfig.class)
public class AuthConfig {

    private static final int HS256_MINIMUM_KEY_BYTES = 32;

    private final JwtTokenConfig jwtTokenConfig;
    private final SecretKey jwtSigningKey;

    public AuthConfig(JwtTokenConfig jwtTokenConfig,
                      @Value("${auth.jwt.secret-base64:}") String secretBase64) {
        this.jwtTokenConfig = jwtTokenConfig;
        this.jwtSigningKey = createSigningKey(secretBase64);
    }

    private SecretKey createSigningKey(String secretBase64) {
        if (secretBase64 == null || secretBase64.isBlank()) {
            throw new IllegalStateException("auth.jwt.secret-base64 must not be blank");
        }

        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secretBase64);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("auth.jwt.secret-base64 must be valid Base64");
        }
        if (keyBytes.length < HS256_MINIMUM_KEY_BYTES) {
            throw new IllegalStateException("auth.jwt.secret-base64 must decode to at least 32 bytes for HS256");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    @Bean
    public JwtParser jwtParser() {
        JwtParserBuilder builder = Jwts.parser()
                .verifyWith(jwtSigningKey)
                .requireIssuer(jwtTokenConfig.getIssuer())
                .requireAudience(jwtTokenConfig.getAudience())
                .clockSkewSeconds(jwtTokenConfig.getClockSkew().getSeconds());
        Jwts.SIG.get().values().stream()
                .filter(algorithm -> !Jwts.SIG.HS256.getId().equals(algorithm.getId()))
                .forEach(builder.sig()::remove);
        return builder.build();
    }

    @Bean
    public JwtService jwtService(JwtParser jwtParser) {
        return new JwtServiceImpl(jwtTokenConfig, jwtSigningKey, jwtParser);
    }
}
