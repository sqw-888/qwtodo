package com.project.platform.config;

import com.project.platform.exception.CustomException;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.annotation.Resource;

@Component
public class LoginInterceptor implements HandlerInterceptor {
    @Resource
    private JwtUtil jwtUtil;
    @Resource private com.project.platform.mapper.AdminMapper admins;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = request.getHeader("token");

        if (token == null || token.trim().isEmpty()) {
            throw new CustomException("请先登录");
        }

        Claims claims = jwtUtil.parseToken(token);
        if (claims == null) {
            throw new CustomException("登录已过期，请重新登录");
        }

        request.setAttribute("adminId", claims.get("adminId"));
        request.setAttribute("username", claims.get("username"));
        request.setAttribute("role", claims.get("role"));
        String path = request.getRequestURI();
        if ((path.equals("/member/group-orders") || path.startsWith("/member/group-orders/")) && !"USER".equals(claims.get("role"))) {
            throw new CustomException("请使用用户账号进入拼单");
        }
        if (path.startsWith("/admin/") || path.startsWith("/platform/")) {
            Integer id = claims.get("adminId", Integer.class);
            var admin = id == null ? null : admins.selectById(id);
            if (!"ADMIN".equals(claims.get("role")) || admin == null || !admin.getUsername().equals(claims.get("username")) || "禁用".equals(admin.getStatus())) {
                throw new CustomException("仅平台管理员可以操作，请登录管理端");
            }
        }
        return true;
    }
}
