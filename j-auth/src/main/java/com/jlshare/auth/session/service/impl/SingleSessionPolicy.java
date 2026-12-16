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

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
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
    private final long maxSessionLifetimeMillis;

    public SingleSessionPolicy(StringRedisTemplate stringRedisTemplate, JwtService jwtService,
                               JwtTokenConfig jwtTokenConfig, ObjectMapper objectMapper, Duration maxSessionLifetime) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.jwtService = jwtService;
        this.jwtTokenConfig = jwtTokenConfig;
        this.objectMapper = objectMapper;
        this.maxSessionLifetimeMillis = maxSessionLifetime.toMillis();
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

        byte[] sessionJson = serializeSession(session);
        byte[] key = (SessionEnums.LoginKey + userId).getBytes(StandardCharsets.UTF_8);
        byte[] field = getLoginPolicy().getBytes(StandardCharsets.UTF_8);
        long expiresAt = sessionExpiresAt(session, refreshExpiresAt);
        List<Object> results = stringRedisTemplate.execute((RedisCallback<List<Object>>) connection ->
                writeSession(connection, key, field, sessionJson, expiresAt));
        checkWriteResults(results);

        return new SessionBean(sessionId, accessToken, accessExpiresAt, refreshToken, refreshExpiresAt);
    }


    @Override
    public void removeOneSession(Long userId, String sid) {

        Long delete = stringRedisTemplate.opsForHash().delete(SessionEnums.LoginKey + userId, getLoginPolicy());

        byte[] key = (SessionEnums.LoginKey + userId).getBytes(StandardCharsets.UTF_8);
        byte[] field = getLoginPolicy().getBytes(StandardCharsets.UTF_8);
        stringRedisTemplate.execute(new RedisCallback<List<Object>>() {
            @Override
            public @Nullable List<Object> doInRedis(RedisConnection connection) throws DataAccessException {

                //执行删除操作之前，要WATCH一下，防止被刷新掉，退出的就不是本次会话了

                connection.watch(key);

                try {
                    byte[] stored = connection.hashCommands().hGet(key, field);

                    String s = new String(stored, StandardCharsets.UTF_8);

                    SessionManageBean sessionManageBean = readSession(s);

                    if (!sid.equals(sessionManageBean.getSessionId())) {
                        throw new IllegalArgumentException("会话不一致");
                    }
                }catch (RuntimeException ex){
                    connection.unwatch();
                    throw new xxxx
                }

                connection.multi();

                connection.commands().del(key);

                connection.exec();



            }
        });




    }

    @Override
    public void updateOneSession(Long userId, String sid, String oldRefreshId,
                                 String newRefreshId, String newAccessId, long newRefreshExpiresAt) {
        if (userId == null || sid == null || sid.isBlank() || oldRefreshId == null || oldRefreshId.isBlank()) {
            throw new BadCredentialsException("刷新令牌缺少会话标识");
        }
        if (newRefreshId == null || newRefreshId.isBlank() || newAccessId == null || newAccessId.isBlank()
                || newRefreshId.equals(oldRefreshId) || newRefreshId.equals(newAccessId)) {
            throw new IllegalArgumentException("续签需要两枚独立的新令牌 ID");
        }

        byte[] key = (SessionEnums.LoginKey + userId).getBytes(StandardCharsets.UTF_8);
        byte[] field = getLoginPolicy().getBytes(StandardCharsets.UTF_8);
        List<Object> results = stringRedisTemplate.execute((RedisCallback<List<Object>>) connection -> {
            // 先 WATCH 再读。若另一请求先完成登录、续签或退出，本次 EXEC 就不能覆盖它。
            connection.watch(key);
            byte[] updatedJson;
            long expiresAt;
            try {
                byte[] stored = connection.hashCommands().hGet(key, field);
                String json = stored == null ? null : new String(stored, StandardCharsets.UTF_8);
                SessionManageBean session = readSession(json);
                if (session.getRefreshId() == null || session.getRefreshId().isBlank() || session.getLoginTime() <= 0) {
                    throw new DataRetrievalFailureException("Redis 会话缺少刷新令牌 ID 或首次登录时间");
                }
                if (!sid.equals(session.getSessionId()) || !oldRefreshId.equals(session.getRefreshId())) {
                    throw new BadCredentialsException("会话已被替换或刷新令牌已使用");
                }
                if (newAccessId.equals(session.getAccessId()) || newAccessId.equals(oldRefreshId)
                        || newRefreshId.equals(session.getAccessId())) {
                    throw new IllegalArgumentException("续签不能复用旧令牌 ID");
                }

                long now = System.currentTimeMillis();
                expiresAt = sessionExpiresAt(session, newRefreshExpiresAt);
                if (expiresAt <= now) {
                    throw new BadCredentialsException("登录会话已到期，请重新登录");
                }
                session.setRefreshId(newRefreshId);
                session.setAccessId(newAccessId);
                session.setLastRefreshTime(now);
                updatedJson = serializeSession(session);
            } catch (RuntimeException ex) {
                // 还未进入 MULTI，放弃监视即可。
                cleanupAfterFailure(connection::unwatch, ex);
                throw ex;
            }
            return writeSession(connection, key, field, updatedJson, expiresAt);
        });

        if (results == null || results.isEmpty()) {
            throw new BadCredentialsException("会话已发生变化，本次续签未提交");
        }
        checkWriteResults(results);
    }

    private long sessionExpiresAt(SessionManageBean session, long refreshExpiresAt) {
        // 续签不改变 loginTime，连续刷新也不能突破会话总时长。
        return Math.min(refreshExpiresAt, Math.addExact(session.getLoginTime(), maxSessionLifetimeMillis));
    }

    private byte[] serializeSession(SessionManageBean session) {
        try {
            return objectMapper.writeValueAsBytes(session);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("无法序列化登录会话", ex);
        }
    }

    private SessionManageBean readSession(String sessionJson) {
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
        return session;
    }

    private List<Object> writeSession(RedisConnection connection, byte[] key, byte[] field,
                                      byte[] sessionJson, long expiresAt) {
        // HSET 覆盖会清除字段的过期时间，必须在同一事务内重新设置。
        connection.multi();
        try {
            connection.hashCommands().hSet(key, field, sessionJson);
            connection.hashCommands().hpExpireAt(key, expiresAt, field);
        } catch (RuntimeException ex) {
            cleanupAfterFailure(connection::discard, ex);
            throw ex;
        }
        return connection.exec();
    }

    // 连接中断时，清理操作本身也可能失败。保留最初的异常和清理异常。
    private void cleanupAfterFailure(Runnable cleanup, RuntimeException original) {
        try {
            cleanup.run();
        } catch (RuntimeException cleanupFailure) {
            if (cleanupFailure != original) {
                original.addSuppressed(cleanupFailure);
            }
        }
    }

    private void checkWriteResults(List<Object> results) {
        // HSET 覆盖已有会话时返回 false，也属于成功。
        if (results == null || results.size() != 2 || !(results.get(0) instanceof Boolean)
                || !List.of(1L).equals(results.get(1))) {
            throw new IllegalStateException("登录会话写入或过期时间设置失败");
        }
    }

    @Override
    public void validateOneSession(Long userId, String sid, String accessId) {
        if (userId == null || sid == null || sid.isBlank() || accessId == null || accessId.isBlank()) {
            throw new BadCredentialsException("访问令牌缺少会话标识");
        }

        // 单会话策略使用固定字段。字段过期或已被删除时，HGET 直接返回 null。
        String key = SessionEnums.LoginKey + userId;
        String sessionJson = stringRedisTemplate.<String, String>opsForHash().get(key, getLoginPolicy());
        SessionManageBean session = readSession(sessionJson);

        // 重新登录会替换 sid。续签时 sid 不变，但旧访问令牌的 jti 必须失效。
        if (!sid.equals(session.getSessionId())) {
            throw new BadCredentialsException("登录会话已被替换");
        }
        if (!accessId.equals(session.getAccessId())) {
            throw new BadCredentialsException("访问令牌已被替换");
        }
    }
}
