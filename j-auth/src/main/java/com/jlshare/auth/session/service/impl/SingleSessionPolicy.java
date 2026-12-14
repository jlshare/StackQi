package com.jlshare.auth.session.service.impl;

import com.jlshare.auth.session.bean.SessionBean;
import com.jlshare.auth.session.bean.SessionEnums;
import com.jlshare.auth.session.service.LoginSessionService;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Collections;

public class SingleSessionPolicy implements LoginSessionService {

    private static final String PolicyName = "SingleSessionPolicy";
    private static final String SimpleLoginPolicyName = "SSP";

    private final StringRedisTemplate stringRedisTemplate;

    public SingleSessionPolicy(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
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

//        String key = SessionEnums.LoginKey + userId;
//        stringRedisTemplate.opsForHash().putIfAbsent(key,getLoginPolicy(),tokenId);
//        stringRedisTemplate.opsForHash().expire(key, Duration.ofMinutes(15L), Collections.singleton(getLoginPolicy()));
//
//
//
//        sessionManageRedisUtil.cache(userId,getLoginPolicy(),tokenId);
        return null;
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
