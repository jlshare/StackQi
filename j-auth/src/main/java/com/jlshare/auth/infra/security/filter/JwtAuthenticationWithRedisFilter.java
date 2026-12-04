package com.jlshare.auth.infra.security.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jlshare.auth.infra.token.bean.TokenContext;
import com.jlshare.auth.infra.token.service.JwtService;
import com.jlshare.auth.rbac.service.ISysUserService;
import com.jlshare.auth.rbac.vo.UserAllRoleAndPermission;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.Security;
import java.util.Map;

public class JwtAuthenticationWithRedisFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;
    private final JwtService jwtService;
    private final ISysUserService sysUserService;

    public JwtAuthenticationWithRedisFilter(ObjectMapper objectMapper, JwtService jwtService,
                                            ISysUserService sysUserService) {
        this.objectMapper = objectMapper;
        this.jwtService = jwtService;
        this.sysUserService = sysUserService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String jwtToken = extractToken(request);
        if (jwtToken == null || jwtToken.isBlank()) {
            writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "请登录！");
            return;
        }

        TokenContext context;
        Long userId;
        try {
            context = jwtService.verify(jwtToken);
            userId = Long.valueOf(context.getSubject());
        } catch (ExpiredJwtException e) {
            writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "登录过期，请重新登录");
            return;
        } catch (JwtException | IllegalArgumentException e) {
            writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "令牌无效");
            return;
        }

        // 接入 Redis 会话校验后，先确认会话有效，再查询角色和权限。
        UserAllRoleAndPermission userAuthorities = sysUserService.getUserAllRoleAndPermission(userId);
        if (userAuthorities == null) {
            writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "用户不存在或已删除");
            return;
        }

        context.putRoleAndPerm(userAuthorities);


        filterChain.doFilter(request,response);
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
