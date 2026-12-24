package com.teamdocs.common;

import com.teamdocs.user.entity.AppUser;
import com.teamdocs.user.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final CookieService cookieService;
    private final UserMapper userMapper;

    public AuthInterceptor(JwtService jwtService, CookieService cookieService, UserMapper userMapper) {
        this.jwtService = jwtService;
        this.cookieService = cookieService;
        this.userMapper = userMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = resolveToken(request);
        if (token == null || token.isBlank()) {
            throw BizException.unauthorized("请先登录");
        }
        Long userId = jwtService.parseUserId(token);
        AppUser user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw BizException.unauthorized("账号不存在或已被停用");
        }
        AuthContext.set(new CurrentUser(user.getId(), user.getUsername(), user.getDisplayName(), user.getSystemRole()));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }

    private String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }
        return cookieService.readToken(request);
    }
}