package com.jlshare.auth.infra.token.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@ConfigurationProperties(prefix = "auth.jwt")
public class JwtTokenConfig {

    private String issuer;
    private String audience;
    private Duration accessTokenTtl;
    private Duration refreshTokenTtl;
    private Duration clockSkew = Duration.ZERO;

    @PostConstruct
    public void validate() {
        if (accessTokenTtl == null || accessTokenTtl.getSeconds() < 1) {
            throw new IllegalStateException("auth.jwt.access-token-ttl must be at least one second");
        }
        if (refreshTokenTtl == null || refreshTokenTtl.getSeconds() < 1) {
            throw new IllegalStateException("auth.jwt.refresh-token-ttl must be at least one second");
        }
        if (clockSkew == null || clockSkew.isNegative()) {
            throw new IllegalStateException("auth.jwt.clock-skew must be zero or positive");
        }

        requireNonBlank(issuer, "auth.jwt.issuer");
        requireNonBlank(audience, "auth.jwt.audience");
    }

    private static void requireNonBlank(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(property + " must not be blank");
        }
    }

    public Instant accessTokenExpiresAt(Instant issuedAt) {
        return issuedAt.truncatedTo(ChronoUnit.SECONDS).plusSeconds(accessTokenTtl.getSeconds());
    }

    public Instant refreshTokenExpiresAt(Instant issuedAt) {
        return issuedAt.truncatedTo(ChronoUnit.SECONDS).plusSeconds(refreshTokenTtl.getSeconds());
    }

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

    public Duration getRefreshTokenTtl() {
        return refreshTokenTtl;
    }

    public void setRefreshTokenTtl(Duration refreshTokenTtl) {
        this.refreshTokenTtl = refreshTokenTtl;
    }

    public Duration getClockSkew() {
        return clockSkew;
    }

    public void setClockSkew(Duration clockSkew) {
        this.clockSkew = clockSkew;
    }
}
