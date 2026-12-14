package com.jlshare.auth.session.service.impl;

import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.session.bean.SessionBean;
import com.jlshare.auth.session.bean.SessionEnums;
import com.jlshare.auth.session.bean.SessionManageBean;
import com.jlshare.auth.session.service.LoginSessionService;

import org.apache.catalina.mbeans.ServiceMBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

public class SingleSessionPolicy implements LoginSessionService {

    private static final String PolicyName = "SingleSessionPolicy";
    private static final String SimpleLoginPolicyName = "SSP";

    private final StringRedisTemplate stringRedisTemplate;
    private final JwtService jwtService;

    public SingleSessionPolicy(StringRedisTemplate stringRedisTemplate, JwtService jwtService) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.jwtService = jwtService;
    }

    @Override
    public String getLoginPolicy() {
        return PolicyName;
    }

    @Override
    public String getSimpleLoginPolicyName() {return SimpleLoginPolicyName;}

    @Override
    public SessionBean createLoginSession(Long userId) {

        if (userId == null) {
            throw new IllegalArgumentException("userId is not null ");
        }

        String key = SessionEnums.LoginKey + userId;

        String accessId = UUID.randomUUID().toString();
        String refreshId = UUID.randomUUID().toString();

        String accessToken = jwtService.issueAccessToken(userId.toString(), accessId);
        String refreshToken = jwtService.issueRefreshToken(userId.toString(), refreshId);

        SessionBean sessionBean = new SessionBean(accessToken, refreshToken);
        SessionManageBean sessionManageBean = new SessionManageBean(accessId, refreshId);


        stringRedisTemplate.opsForHash().putIfAbsent(key,getLoginPolicy(),sessionManageBean.toString());
        stringRedisTemplate.opsForHash().expire(key, Duration.ofMinutes(15L), Collections.singleton(getLoginPolicy()));

        return sessionBean;
    }


    @Override
    public void removeOneSession() {

    }

    @Override
    public void updateOneSession() {

    }

    @Override
    public void validateOneSession() {

    }
}
