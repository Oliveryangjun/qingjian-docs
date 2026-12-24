package com.qingjian.auth;

import com.qingjian.auth.dto.LoginDTO;
import com.qingjian.auth.vo.AuthUserVO;

public interface AuthService {

    /** 校验账号密码，返回用户信息与 JWT。 */
    LoginResult login(LoginDTO dto);

    record LoginResult(String token, AuthUserVO user) {
    }
}