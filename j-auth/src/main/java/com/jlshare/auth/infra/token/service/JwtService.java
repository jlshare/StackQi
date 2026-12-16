package com.jlshare.auth.infra.token.service;

import com.jlshare.auth.infra.token.bean.DeviceType;
import com.jlshare.auth.infra.token.bean.TokenContext;

import java.time.Instant;

/**
 * 同一次登录的访问令牌和刷新令牌共用用户标识（sub）、会话 ID（sid）和设备类型（device_type）。
 * 每枚令牌使用独立的 tokenId（jti）。续签时沿用原会话 ID 和设备类型。
 */
public interface JwtService {

    /** 为指定用户签发访问令牌，供业务接口鉴权。 */
    default String issueAccessToken(String subject, String tokenId, String sessionId, DeviceType deviceType) {
        return issueAccessToken(subject, tokenId, sessionId, deviceType, Instant.now());
    }

    /** 同一次登录签发两枚令牌时，传入同一个服务端签发时间。 */
    String issueAccessToken(String subject, String tokenId, String sessionId, DeviceType deviceType, Instant issuedAt);

    /** 为指定用户签发刷新令牌，供会话续签使用。 */
    default String issueRefreshToken(String subject, String tokenId, String sessionId, DeviceType deviceType) {
        return issueRefreshToken(subject, tokenId, sessionId, deviceType, Instant.now());
    }

    String issueRefreshToken(String subject, String tokenId, String sessionId, DeviceType deviceType, Instant issuedAt);

    /** 校验访问令牌的签名、签发者、受众、有效期和用途。 */
    TokenContext verifyAccessToken(String accessToken);

    /** 校验刷新令牌，返回续签所需的用户标识和令牌信息。 */
    TokenContext verifyRefreshToken(String refreshToken);
}
