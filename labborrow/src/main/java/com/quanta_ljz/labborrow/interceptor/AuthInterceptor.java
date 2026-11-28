package com.quanta_ljz.labborrow.interceptor;

import com.quanta_ljz.labborrow.exception.BusinessException;
import com.quanta_ljz.labborrow.util.JwtUtil;
import com.quanta_ljz.labborrow.util.UserContext;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 1. 如果是跨域预检请求，直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // 2. 从请求头拿 Token
        String token = request.getHeader("Authorization");
        if (token == null || !token.startsWith("Bearer ")) {
            throw new BusinessException("UNAUTHORIZED", "未登录或无有效凭证");
        }

        // 3. 解析 Token
        Claims claims = jwtUtil.getClaimsFromToken(token.substring(7)); // 去掉 "Bearer "
        if (claims == null) {
            throw new BusinessException("UNAUTHORIZED", "登录已过期，请重新登录");
        }

        // 4. 把解析出来的用户信息存入本地线程
        UserContext.setUserId(((Number) claims.get("userId")).longValue());
        UserContext.setRole((String) claims.get("role"));

        return true; // 放行
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 请求结束，清理数据
        UserContext.clear();
    }
}