package com.qingjian.auth;

import com.qingjian.auth.dto.LoginDTO;
import com.qingjian.auth.vo.AuthUserVO;
import com.qingjian.common.ApiResponse;
import com.qingjian.common.BizException;
import com.qingjian.common.CookieService;
import com.qingjian.common.JwtService;
import com.qingjian.user.entity.AppUser;
import com.qingjian.user.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CookieService cookieService;
    private final JwtService jwtService;
    private final UserMapper userMapper;

    public AuthController(AuthService authService, CookieService cookieService, JwtService jwtService,
                          UserMapper userMapper) {
        this.authService = authService;
        this.cookieService = cookieService;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
    }

    @PostMapping("/login")
    public ApiResponse<AuthUserVO> login(@Valid @RequestBody LoginDTO dto, HttpServletResponse response) {
        AuthService.LoginResult result = authService.login(dto);
        cookieService.writeToken(response, result.token(), jwtService.getExpire());
        return ApiResponse.ok(result.user());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletResponse response) {
        cookieService.clear(response);
        return ApiResponse.ok();
    }

    /** 供前端启动时探测登录态：未登录或登录态失效返回 data=null，不抛 401。 */
    @GetMapping("/me")
    public ApiResponse<AuthUserVO> me(HttpServletRequest request, HttpServletResponse response) {
        String token = resolveToken(request);
        if (token == null || token.isBlank()) {
            return ApiResponse.ok(null);
        }
        try {
            AppUser user = userMapper.selectById(jwtService.parseUserId(token));
            if (user == null || user.getStatus() == null || user.getStatus() != 1) {
                cookieService.clear(response);
                return ApiResponse.ok(null);
            }
            return ApiResponse.ok(new AuthUserVO(user.getId(), user.getUsername(), user.getDisplayName(), user.getSystemRole()));
        } catch (BizException ex) {
            cookieService.clear(response);
            return ApiResponse.ok(null);
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }
        return cookieService.readToken(request);
    }
}