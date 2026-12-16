package com.jlshare.auth.session.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "auth.session")
public class SessionProperties {

    private String policy;
    private Duration maxSessionLifetime;

    public String getPolicy() {
        return policy;
    }

    public void setPolicy(String policy) {
        this.policy = policy;
    }

    public Duration getMaxSessionLifetime() {
        return maxSessionLifetime;
    }

    public void setMaxSessionLifetime(Duration maxSessionLifetime) {
        this.maxSessionLifetime = maxSessionLifetime;
    }

    @PostConstruct
    public void validate() {
        if (maxSessionLifetime == null || maxSessionLifetime.getSeconds() < 1) {
            throw new IllegalStateException("auth.session.max-session-lifetime must be at least one second");
        }
    }
}
