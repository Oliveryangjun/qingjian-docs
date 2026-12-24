package com.qingjian.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginDTO {

    /** 登录名 */
    @NotBlank(message = "请输入用户名")
    private String username;

    /** 登录密码 */
    @NotBlank(message = "请输入密码")
    private String password;
}