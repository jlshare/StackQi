package com.jlshare.auth.login.service;


import com.jlshare.auth.login.bean.LoginUser;
import com.jlshare.auth.login.dto.LoginReq;
import com.jlshare.auth.session.bean.SessionBean;
import com.jlshare.auth.session.service.LoginSessionService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;

    private final LoginSessionService loginSessionService;

    public AuthService(
            AuthenticationManager authenticationManager,
            LoginSessionService loginSessionService) {

        this.authenticationManager = authenticationManager;
        this.loginSessionService = loginSessionService;
    }




    public SessionBean login(LoginReq req) {

        // 1. 构建未认证的身份信息
        UsernamePasswordAuthenticationToken authenticationToken =
                UsernamePasswordAuthenticationToken.unauthenticated(
                        req.getUsername(),
                        req.getPassword()
                );

        // 2. 交给 Spring Security 认证
        Authentication authentication =
                authenticationManager.authenticate(authenticationToken);

        // 3. 获取认证成功的用户信息
        LoginUser loginUser =
                (LoginUser) authentication.getPrincipal();

        // 4. 创建登录会话，签发双 Token
        return loginSessionService.createLoginSession(
                loginUser.getUserId(),
                req.getDeviceType(),
                req.getDeviceId(),
                req.getDeviceName()
        );
    }






}
