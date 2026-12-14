package com.jlshare.auth.infra.token.service;

import com.jlshare.auth.infra.token.bean.TokenContext;

/**
 * 签发时，调用方传入用户标识 subject（sub）和本次令牌的唯一标识 tokenId（jti）。
 * 验签后可通过 {@link TokenContext#getTokenId()} 读取该标识。
 */
public interface JwtService {

    /** 为指定用户签发访问令牌，供业务接口鉴权。 */
    String issueAccessToken(String subject, String tokenId);

    /** 为指定用户签发刷新令牌，供会话续签使用。 */
    String issueRefreshToken(String subject, String tokenId);

    /** 校验访问令牌的签名、签发者、受众、有效期和用途。 */
    TokenContext verifyAccessToken(String accessToken);

    /** 校验刷新令牌，返回续签所需的用户标识和令牌信息。 */
    TokenContext verifyRefreshToken(String refreshToken);
}
