package com.jlshare.auth.infra.token.service;

import com.jlshare.auth.infra.token.bean.TokenContext;

public interface JwtService {

    String issue(String subject);

    TokenContext verify(String jwtToken);


}
