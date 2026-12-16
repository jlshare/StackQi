package com.jlshare.auth.infra.security.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.security.filter.JwtAuthenticationWithRedisFilter;
import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.rbac.service.ISysUserService;
import com.jlshare.auth.session.service.LoginSessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;


public class SecurityConfig {


    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper,
                                                   JwtService jwtService, LoginSessionService loginSessionService,
                                                   ISysUserService sysUserService) throws Exception {
        JwtAuthenticationWithRedisFilter jwtAuthenticationWithRedisFilter =
                new JwtAuthenticationWithRedisFilter(objectMapper, jwtService, loginSessionService, sysUserService);

        //策略
        //关闭CSRF，前后端分离，关闭跨站防护
        //双jwt-Token，无状态Token-STATELESS，禁用session
        //无需鉴权的接口放行，其余接口进行鉴权


        //http://localhost:8080/doc.html
        //http://localhost:8080/swagger-ui.html


        http
                //关闭CSRF
                .csrf(AbstractHttpConfigurer::disable)
                //无状态Token
                .sessionManagement(
                        session ->
                                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                //鉴权白名单
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(
                                                "/public/**",
                                                "/doc.html",
                                                "/swagger-ui.html",
                                                "/swagger-ui/**",
                                                "/v3/api-docs/**",
                                                "/webjars/**",
                                                "/favicon.ico",
                                                "/auth-n"
                                        ).permitAll()
                                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationWithRedisFilter, UsernamePasswordAuthenticationFilter.class);


        return http.build();
    }


}
