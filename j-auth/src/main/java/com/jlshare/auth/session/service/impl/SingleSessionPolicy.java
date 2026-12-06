package com.jlshare.auth.session.service.impl;

import com.jlshare.auth.session.service.LoginSessionService;
import com.jlshare.auth.session.util.SessionManageRedisUtil;
import org.springframework.data.redis.core.RedisTemplate;

public class SingleSessionPolicy implements LoginSessionService {

    private static final String PolicyName = "SingleSessionPolicy";

    private final SessionManageRedisUtil sessionManageRedisUtil;

    public SingleSessionPolicy(SessionManageRedisUtil sessionManageRedisUtil) {
        this.sessionManageRedisUtil = sessionManageRedisUtil;
    }

    @Override
    public String getLoginPolicy() {
        return PolicyName;
    }

    @Override
    public void createLoginSession() {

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
