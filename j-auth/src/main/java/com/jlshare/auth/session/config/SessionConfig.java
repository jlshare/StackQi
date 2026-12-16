package com.jlshare.auth.session.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.session.service.LoginSessionService;
import com.jlshare.auth.session.service.impl.SingleSessionPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
@EnableConfigurationProperties(SessionProperties.class)
public class SessionConfig {

    private final SessionProperties sessionProperties;
    private final StringRedisTemplate stringRedisTemplate;


    public SessionConfig(SessionProperties sessionProperties, StringRedisTemplate stringRedisTemplate) {
        this.sessionProperties = sessionProperties;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Bean
    public LoginSessionService loginSessionService(JwtService jwtService, JwtTokenConfig jwtTokenConfig,
                                                   ObjectMapper objectMapper) {
        return new SingleSessionPolicy(stringRedisTemplate, jwtService, jwtTokenConfig, objectMapper,
                sessionProperties.getMaxSessionLifetime());
    }





}
