package com.jlshare.auth.session.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.token.bean.DeviceType;
import com.jlshare.auth.infra.token.config.JwtTokenConfig;
import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.session.bean.SessionBean;
import com.jlshare.auth.session.bean.SessionEnums;
import com.jlshare.auth.session.bean.SessionManageBean;
import com.jlshare.auth.session.service.LoginSessionService;

import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class SingleSessionPolicy implements LoginSessionService {

    private static final String PolicyName = "SingleSessionPolicy";
    private static final String SimpleLoginPolicyName = "SSP";

    private final StringRedisTemplate stringRedisTemplate;
    private final JwtService jwtService;
    private final JwtTokenConfig jwtTokenConfig;
    private final ObjectMapper objectMapper;

    public SingleSessionPolicy(StringRedisTemplate stringRedisTemplate, JwtService jwtService,
                               JwtTokenConfig jwtTokenConfig, ObjectMapper objectMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.jwtService = jwtService;
        this.jwtTokenConfig = jwtTokenConfig;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getLoginPolicy() {
        return PolicyName;
    }

    @Override
    public String getSimpleLoginPolicyName() {return SimpleLoginPolicyName;}

    @Override
    public SessionBean createLoginSession(Long userId, DeviceType deviceType, String deviceId, String deviceName) {

        if (userId == null) {
            throw new IllegalArgumentException("userId must not be null");
        }
        if (deviceType == null) {
            throw new IllegalArgumentException("deviceType must not be null");
        }

        Instant issuedAt = Instant.now();
        String subject = userId.toString();
        String sessionId = UUID.randomUUID().toString();
        String accessId = UUID.randomUUID().toString();
        String refreshId = UUID.randomUUID().toString();

        String accessToken = jwtService.issueAccessToken(subject, accessId, sessionId, deviceType, issuedAt);
        String refreshToken = jwtService.issueRefreshToken(subject, refreshId, sessionId, deviceType, issuedAt);
        long accessExpiresAt = jwtTokenConfig.accessTokenExpiresAt(issuedAt).toEpochMilli();
        long refreshExpiresAt = jwtTokenConfig.refreshTokenExpiresAt(issuedAt).toEpochMilli();

        SessionManageBean session = new SessionManageBean();
        session.setSessionId(sessionId);
        session.setAccessId(accessId);
        session.setRefreshId(refreshId);
        session.setDeviceType(deviceType);
        session.setDeviceId(deviceId);
        session.setDeviceName(deviceName);
        session.setLoginTime(issuedAt.toEpochMilli());

        byte[] sessionJson;
        try {
            sessionJson = objectMapper.writeValueAsBytes(session);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("无法序列化登录会话", ex);
        }
        byte[] key = (SessionEnums.LoginKey + userId).getBytes(StandardCharsets.UTF_8);
        byte[] field = getLoginPolicy().getBytes(StandardCharsets.UTF_8);
        // 固定 Field 只保留最近一次提交的登录。写入与过期时间在同一连接上一起提交。
        List<Object> results = stringRedisTemplate.execute((RedisCallback<List<Object>>) connection -> {
            connection.multi();
            try {
                connection.hashCommands().hSet(key, field, sessionJson);
                connection.hashCommands().hpExpireAt(key, refreshExpiresAt, field);
            } catch (RuntimeException ex) {
                connection.discard();
                throw ex;
            }
            return connection.exec();
        });
        // HSET 覆盖已有会话时返回 false，也属于成功。过期命令应返回一个设置成功的字段。
        if (results == null || results.size() != 2 || !(results.get(0) instanceof Boolean)
                || !List.of(1L).equals(results.get(1))) {
            throw new IllegalStateException("登录会话写入或过期时间设置失败");
        }

        return new SessionBean(sessionId, accessToken, accessExpiresAt, refreshToken, refreshExpiresAt);
    }


    @Override
    public void removeOneSession() {

    }

    @Override
    public void updateOneSession(Long userId, String sid, String refreshId,String accessId) {

        if (userId == null || sid ==null || sid.isBlank() || refreshId ==null || refreshId.isBlank()) {
            throw new BadCredentialsException("刷新会话时缺少相关信息");
        }
        String key = SessionEnums.LoginKey + userId;

        String sessionJson = stringRedisTemplate.<String, String>opsForHash().get(key, getLoginPolicy());

        if (sessionJson == null) {
            throw new BadCredentialsException("登录会话已失效,请重新登录");
        }

        SessionManageBean sessionManageBean;
        try {
            sessionManageBean= objectMapper.readValue(sessionJson, SessionManageBean.class);
        } catch (JsonProcessingException e) {
            throw new DataRetrievalFailureException("无法解析 Redis 登录会话", e);
        }
        //更新会话，那么会话id要一致，因为这是单会话登录
        if (! sid.equals(sessionManageBean.getSessionId())) {
            throw new BadCredentialsException("登录会话已失效,请重新登录");
        }
        //刷新令牌和访问令牌都可能会更新。当刷新访问令牌时，此时知道刷新id。当刷新 刷新令牌的时候，访问令牌是有可能不需要刷新的。

        sessionManageBean.setRefreshId(refreshId);

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(sessionManageBean);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法序列化登录会话", e);
        }


        stringRedisTemplate.execute((RedisCallback<List<Object>>) action ->{
            action.multi();

            action.hashCommands().hSet(key.getBytes(StandardCharsets.UTF_8),getLoginPolicy().getBytes(StandardCharsets.UTF_8),bytes);
            action.hashCommands().hpExpire()



        });








    }

    @Override
    public void validateOneSession(Long userId, String sid, String accessId) {
        if (userId == null || sid == null || sid.isBlank() || accessId == null || accessId.isBlank()) {
            throw new BadCredentialsException("访问令牌缺少会话标识");
        }

        // 单会话策略使用固定字段。字段过期或已被删除时，HGET 直接返回 null。
        String key = SessionEnums.LoginKey + userId;
        String sessionJson = stringRedisTemplate.<String, String>opsForHash().get(key, getLoginPolicy());
        if (sessionJson == null) {
            throw new BadCredentialsException("登录会话已失效");
        }

        SessionManageBean session;
        try {
            session = objectMapper.readValue(sessionJson, SessionManageBean.class);
        } catch (JsonProcessingException ex) {
            throw new DataRetrievalFailureException("无法解析 Redis 登录会话", ex);
        }
        if (session == null || session.getSessionId() == null || session.getAccessId() == null) {
            throw new DataRetrievalFailureException("Redis 登录会话缺少必要字段");
        }

        // 重新登录会替换 sid。续签时 sid 不变，但旧访问令牌的 jti 必须失效。
        if (!sid.equals(session.getSessionId())) {
            throw new BadCredentialsException("登录会话已被替换");
        }
        if (!accessId.equals(session.getAccessId())) {
            throw new BadCredentialsException("访问令牌已被替换");
        }
    }
}
