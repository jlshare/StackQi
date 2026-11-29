package com.jlshare.auth.infra.token.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Base64;

@Component
@ConfigurationProperties(prefix = "auth")
public class JwtTokenConfig {

    private static final int HS256_MINIMUM_KEY_BYTES = 32;

    private final Jwt jwt = new Jwt();
    private final RefreshToken refreshToken = new RefreshToken();

    public Jwt getJwt() {
        return jwt;
    }

    public RefreshToken getRefreshToken() {
        return refreshToken;
    }

    @PostConstruct
    void validate() {
        requirePositive(jwt.accessTokenTtl, "auth.jwt.access-token-ttl");
        requirePositive(refreshToken.idleTimeout, "auth.refresh-token.idle-timeout");
        requirePositive(refreshToken.maxSessionLifetime, "auth.refresh-token.max-session-lifetime");

        if (jwt.clockSkew.isNegative()) {
            throw new IllegalStateException("auth.jwt.clock-skew must be zero or positive");
        }

        if (jwt.secretBase64 == null || jwt.secretBase64.isBlank()) {
            throw new IllegalStateException("Set AUTH_JWT_SECRET_BASE64 to a Base64-encoded HS256 key");
        }

        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(jwt.secretBase64);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("auth.jwt.secret-base64 must be valid Base64");
        }
        if (keyBytes.length < HS256_MINIMUM_KEY_BYTES) {
            throw new IllegalStateException("auth.jwt.secret-base64 must decode to at least 32 bytes for HS256");
        }
    }

    private static void requirePositive(Duration duration, String property) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalStateException(property + " must be a positive duration");
        }
    }

    public static class Jwt {

        private String issuer;
        private String audience;
        private Duration accessTokenTtl;
        private String secretBase64;
        private Duration clockSkew = Duration.ZERO;

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getAudience() {
            return audience;
        }

        public void setAudience(String audience) {
            this.audience = audience;
        }

        public Duration getAccessTokenTtl() {
            return accessTokenTtl;
        }

        public void setAccessTokenTtl(Duration accessTokenTtl) {
            this.accessTokenTtl = accessTokenTtl;
        }

        public String getSecretBase64() {
            return secretBase64;
        }

        public void setSecretBase64(String secretBase64) {
            this.secretBase64 = secretBase64;
        }

        public Duration getClockSkew() {
            return clockSkew;
        }

        public void setClockSkew(Duration clockSkew) {
            this.clockSkew = clockSkew;
        }
    }

    public static class RefreshToken {

        private Duration idleTimeout;
        private Duration maxSessionLifetime;

        public Duration getIdleTimeout() {
            return idleTimeout;
        }

        public void setIdleTimeout(Duration idleTimeout) {
            this.idleTimeout = idleTimeout;
        }

        public Duration getMaxSessionLifetime() {
            return maxSessionLifetime;
        }

        public void setMaxSessionLifetime(Duration maxSessionLifetime) {
            this.maxSessionLifetime = maxSessionLifetime;
        }
    }
}
