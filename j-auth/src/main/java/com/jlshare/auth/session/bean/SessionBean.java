package com.jlshare.auth.session.bean;

/** 登录成功后返回给客户端的会话信息，过期时间为 Unix 毫秒时间戳。 */
public final class SessionBean {

    private final String sessionId;
    private final String accessToken;
    private final long accessTokenExpiresAt;
    private final String refreshToken;
    private final long refreshTokenExpiresAt;

    public SessionBean(String sessionId, String accessToken, long accessTokenExpiresAt,
                       String refreshToken, long refreshTokenExpiresAt) {
        this.sessionId = sessionId;
        this.accessToken = accessToken;
        this.accessTokenExpiresAt = accessTokenExpiresAt;
        this.refreshToken = refreshToken;
        this.refreshTokenExpiresAt = refreshTokenExpiresAt;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getTokenType() {
        return "Bearer";
    }

    public String getAccessToken() {
        return accessToken;
    }

    public long getAccessTokenExpiresAt() {
        return accessTokenExpiresAt;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public long getRefreshTokenExpiresAt() {
        return refreshTokenExpiresAt;
    }
}
