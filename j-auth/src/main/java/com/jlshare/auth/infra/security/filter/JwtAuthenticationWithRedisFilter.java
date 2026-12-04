package com.jlshare.auth.infra.security.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.token.bean.JwtToken;
import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.service.JwtService;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;

public class JwtAuthenticationWithRedisFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;

    private final JwtService jwtService;

    public JwtAuthenticationWithRedisFilter(ObjectMapper objectMapper, JwtService jwtService) {
        this.objectMapper = objectMapper;
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {

        // 1. 从请求头中获取 token,去掉前缀，获得真实的token
        String jwtToken = extractToken(request);

        if (jwtToken == null || jwtToken.isBlank()) {
            writeErrorResponse(response, 401,"请登录！");
        }


        try {
            TokenContext context = jwtService.verify(jwtToken);

            //拿到没过期的 令牌信息，需要在redis中确认登录设备等等，来限制登录设备








        }catch (ExpiredJwtException e){
            writeErrorResponse(response, 401,"登录过期,请重新登录");
        }catch (JwtException | IllegalArgumentException e){
            writeErrorResponse(response,401,"token无效或已被篡改");
        }




    }


    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }


    private void writeErrorResponse(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), Map.of("message", message));
    }

}
