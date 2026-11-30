package com.jlshare.auth.infra.token.service;

import com.jlshare.auth.infra.token.bean.TokenContext;

public interface JwtService {

    /**
     * 签发JWT-token
     * @param subject 主题，用户id
     * @return JWT-token
     */
    String issue(String subject);

    /**
     * 验签，防篡改，校验签发者、受众、过期
     * @param jwtToken  JWT-token
     * @return 上下文，用于后续逻辑
     */
    TokenContext verify(String jwtToken);


}
