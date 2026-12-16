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
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 每个用户只保留一个登录会话，所有设备共用同一个 Redis Hash 字段。 */
public class SingleSessionPolicy implements LoginSessionService {

    private static final String POLICY_NAME = "SingleSessionPolicy";
    private static final String SESSION_FIELD = "SSP";
    private static final byte[] SESSION_FIELD_BYTES = SESSION_FIELD.getBytes(StandardCharsets.UTF_8);
    private static final int MAX_LOGOUT_ATTEMPTS = 3;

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
        return POLICY_NAME;
    }

    @Override
    public String getSimpleLoginPolicyName() {
        return SESSION_FIELD;
    }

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
        byte[] key = sessionKey(userId).getBytes(StandardCharsets.UTF_8);
        long expiresAt = sessionExpiresAt(session, refreshExpiresAt);
        List<Object> results = stringRedisTemplate.execute((RedisCallback<List<Object>>) connection ->
                writeSession(connection, key, sessionJson, expiresAt));
        checkWriteResults(results);

        return new SessionBean(sessionId, accessToken, accessExpiresAt, refreshToken, refreshExpiresAt);
    }

    @Override
    public void validateOneSession(Long userId, String sid, String accessId) {
        if (userId == null || sid == null || sid.isBlank() || accessId == null || accessId.isBlank()) {
            throw new BadCredentialsException("访问令牌缺少会话标识");
        }

        // 单会话策略使用固定字段。字段过期或已被删除时，HGET 直接返回 null。
        String key = sessionKey(userId);
        String sessionJson = stringRedisTemplate.<String, String>opsForHash().get(key, SESSION_FIELD);
        SessionManageBean session = parseSession(sessionJson);

        // 重新登录会替换 sid。续签时 sid 不变，但旧访问令牌的 jti 必须失效。
        if (!sid.equals(session.getSessionId())) {
            throw new BadCredentialsException("登录会话已被替换");
        }
        if (!accessId.equals(session.getAccessId())) {
            throw new BadCredentialsException("访问令牌已被替换");
        }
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

        byte[] key = sessionKey(userId).getBytes(StandardCharsets.UTF_8);
        List<Object> results = stringRedisTemplate.execute((RedisCallback<List<Object>>) connection -> {
            // 先 WATCH 再读。若另一请求先完成登录、续签或退出，本次 EXEC 就不能覆盖它。
            connection.watch(key);
            byte[] updatedJson;
            long expiresAt;
            try {
                SessionManageBean session = parseSession(readSessionJson(connection, key));
                validateRotation(session, sid, oldRefreshId, newRefreshId, newAccessId);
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
            return writeSession(connection, key, updatedJson, expiresAt);
        });

        if (results == null || results.isEmpty()) {
            throw new BadCredentialsException("会话已发生变化，本次续签未提交");
        }
        checkWriteResults(results);
    }

    @Override
    public void removeOneSession(Long userId, String sid) {
        if (userId == null || sid == null || sid.isBlank()) {
            throw new IllegalArgumentException("退出登录需要用户 ID 和会话 ID");
        }

        byte[] key = sessionKey(userId).getBytes(StandardCharsets.UTF_8);
        // 续签会保留 sid，重新登录会替换 sid。冲突后必须重新读取并判断，不能直接重发 HDEL。
        for (int attempt = 0; attempt < MAX_LOGOUT_ATTEMPTS; attempt++) {
            Boolean completed = stringRedisTemplate.execute((RedisCallback<Boolean>) connection ->
                    tryRemoveSession(connection, key, sid));
            if (completed == null) {
                throw new IllegalStateException("未取得退出登录的执行结果");
            }
            if (completed) {
                return;
            }
        }
        throw new OptimisticLockingFailureException("会话持续发生变化，退出未完成，请重试");
    }

    private void validateRotation(SessionManageBean session, String sid, String oldRefreshId,
                                  String newRefreshId, String newAccessId) {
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
    }

    /** 返回 false 仅表示 WATCH 冲突，本次事务没有执行。 */
    private boolean tryRemoveSession(RedisConnection connection, byte[] key, String sid) {
        connection.watch(key);
        boolean matches;
        try {
            String json = readSessionJson(connection, key);
            matches = json != null && sid.equals(parseSession(json).getSessionId());
        } catch (RuntimeException ex) {
            cleanupAfterFailure(connection::unwatch, ex);
            throw ex;
        }

        // 已退出、已过期或已被另一会话替换，目标 sid 都已不在线。
        if (!matches) {
            connection.unwatch();
            return true;
        }

        connection.multi();
        try {
            connection.hashCommands().hDel(key, SESSION_FIELD_BYTES);
        } catch (RuntimeException ex) {
            cleanupAfterFailure(connection::discard, ex);
            throw ex;
        }

        List<Object> results = connection.exec();
        if (results == null || results.isEmpty()) {
            return false;
        }
        // 只入队了一条 HDEL，返回值是删除的字段数。0 表示字段已经不存在。
        if (!List.of(1L).equals(results) && !List.of(0L).equals(results)) {
            throw new IllegalStateException("删除登录会话时收到异常的 Redis 返回值");
        }
        return true;
    }

    private String sessionKey(Long userId) {
        return SessionEnums.LoginKey + userId;
    }

    private String readSessionJson(RedisConnection connection, byte[] key) {
        byte[] stored = connection.hashCommands().hGet(key, SESSION_FIELD_BYTES);
        return stored == null ? null : new String(stored, StandardCharsets.UTF_8);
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

    private SessionManageBean parseSession(String sessionJson) {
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

    private List<Object> writeSession(RedisConnection connection, byte[] key,
                                      byte[] sessionJson, long expiresAt) {
        // HSET 覆盖会清除字段的过期时间，必须在同一事务内重新设置。
        connection.multi();
        try {
            connection.hashCommands().hSet(key, SESSION_FIELD_BYTES, sessionJson);
            connection.hashCommands().hpExpireAt(key, expiresAt, SESSION_FIELD_BYTES);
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
}
