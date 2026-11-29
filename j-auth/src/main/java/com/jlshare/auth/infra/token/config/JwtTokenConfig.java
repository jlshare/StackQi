package com.jlshare.auth.infra.token.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Base64;

@ConfigurationProperties(prefix = "auth.jwt")
public class JwtTokenConfig {

    private static final int HS256_MINIMUM_KEY_BYTES = 32;

    private String issuer;
    private String audience;
    private Duration accessTokenTtl;
    private String secretBase64;
    private Duration clockSkew = Duration.ZERO;



    @PostConstruct
    public void validate() {
        if (accessTokenTtl == null || accessTokenTtl.getSeconds() < 1) {
            throw new IllegalStateException("auth.jwt.access-token-ttl must be at least one second");
        }
        if (clockSkew == null || clockSkew.isNegative()) {
            throw new IllegalStateException("auth.jwt.clock-skew must be zero or positive");
        }

        requireNonBlank(issuer, "auth.jwt.issuer");
        requireNonBlank(secretBase64, "auth.jwt.secret-base64");
        requireNonBlank(audience, "auth.jwt.audience");

        int keyLength;
        try {
            keyLength = Base64.getDecoder().decode(secretBase64).length;
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("auth.jwt.secret-base64 must be valid Base64");
        }
        if (keyLength < HS256_MINIMUM_KEY_BYTES) {
            throw new IllegalStateException("auth.jwt.secret-base64 must decode to at least 32 bytes for HS256");
        }
    }

    private static void requireNonBlank(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(property + " must not be blank");
        }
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
