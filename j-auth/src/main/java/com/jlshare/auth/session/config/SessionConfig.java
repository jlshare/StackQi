package com.jlshare.auth.session.config;

import com.jlshare.auth.session.service.LoginSessionService;
import com.jlshare.auth.session.service.impl.SingleSessionPolicy;
import com.jlshare.auth.session.util.SessionManageRedisUtil;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;

@Configuration
@EnableConfigurationProperties(SessionProperties.class)
public class SessionConfig {

    private final SessionProperties sessionProperties;
    private final SessionManageRedisUtil sessionManageRedisUtil;

    public SessionConfig(SessionProperties sessionProperties, SessionManageRedisUtil sessionManageRedisUtil) {
        this.sessionProperties = sessionProperties;
        this.sessionManageRedisUtil = sessionManageRedisUtil;
    }

    @Bean
    public LoginSessionService loginSessionService(){


        return new SingleSessionPolicy(sessionManageRedisUtil);


    }





}
