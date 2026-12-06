package com.jlshare.auth.session.util;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class SessionManageRedisUtil {

    private final RedisTemplate<String,String> stringRedisTemplate;

    public SessionManageRedisUtil(RedisTemplate<String, String> stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public  void cache(Long userId){



    }





}
