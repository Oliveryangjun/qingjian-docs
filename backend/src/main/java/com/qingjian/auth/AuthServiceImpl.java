package com.qingjian.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.qingjian.auth.dto.LoginDTO;
import com.qingjian.auth.vo.AuthUserVO;
import com.qingjian.common.BizException;
import com.qingjian.common.JwtService;
import com.qingjian.user.entity.AppUser;
import com.qingjian.user.mapper.UserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    public LoginResult login(LoginDTO dto) {
        AppUser user = findByUsername(dto.getUsername().trim());
        verifyPassword(user, dto.getPassword());
        verifyEnabled(user);
        String token = jwtService.createToken(user.getId());
        return new LoginResult(token, toAuthUser(user));
    }

    private AppUser findByUsername(String username) {
        AppUser user = userMapper.selectOne(Wrappers.<AppUser>lambdaQuery().eq(AppUser::getUsername, username));
        if (user == null) {
            throw BizException.unauthorized("用户名或密码错误");
        }
        return user;
    }

    private void verifyPassword(AppUser user, String rawPassword) {
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw BizException.unauthorized("用户名或密码错误");
        }
    }

    private void verifyEnabled(AppUser user) {
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw BizException.forbidden("账号已被停用，请联系管理员");
        }
    }

    private AuthUserVO toAuthUser(AppUser user) {
        return new AuthUserVO(user.getId(), user.getUsername(), user.getDisplayName(), user.getSystemRole());
    }
}