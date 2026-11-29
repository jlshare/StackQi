package com.jlshare.auth.infra.token.config;

import com.jlshare.auth.infra.token.service.JwtService2;
import com.jlshare.auth.infra.token.service.impl.JwtServiceImpl2;
import io.jsonwebtoken.security.Keys;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.crypto.SecretKey;
import java.util.Base64;

@Configuration
@EnableConfigurationProperties(JwtTokenConfig.class)
public class AuthConfig {

    private final JwtTokenConfig jwtTokenConfig;

    private final SecretKey jwtSigningKey;

    public AuthConfig(JwtTokenConfig jwtTokenConfig) {
        this.jwtTokenConfig = jwtTokenConfig;
        this.jwtSigningKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(jwtTokenConfig.getSecretBase64()));
    }


    @Bean
    public JwtService2 jwtService() {
        return new JwtServiceImpl2();
    }
}
