package com.jlshare.auth.infra.token.service;

import com.jlshare.auth.infra.token.bean.JwtToken;
import com.jlshare.auth.infra.token.bean.TokenContext;

public interface JwtService {

    JwtToken issue();

    TokenContext verify();



}
