package com.jlshare.auth.infra.token.bean;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "对外签发的jwtToken")
public class JwtToken {

    @Schema(description = "签名后的 JWT 字符串")
    private final String token;

    @Schema(description = "token唯一编号jti，供后续多会话管理，以及剔除会话使用")
    private final String tokenId;

    @Schema(description = "稳定身份标识，例如userId")
    private final String subject;

    @Schema(description = "签发时间，毫秒时间戳")
    private final long issuedAt;

    @Schema(description = "失效时间，毫秒时间戳")
    private final long expiresAt;

    public JwtToken(String token, String tokenId, String subject, long issuedAt, long expiresAt) {
        this.token = token;
        this.tokenId = tokenId;
        this.subject = subject;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
    }

    public String getToken() {
        return token;
    }

    public String getTokenId() {
        return tokenId;
    }

    public String getSubject() {
        return subject;
    }

    public long getIssuedAt() {
        return issuedAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }


}
