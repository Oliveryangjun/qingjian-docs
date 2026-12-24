package com.teamdocs.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class MemberAddDTO {

    /** 要添加用户的登录名 */
    @NotBlank(message = "请输入用户名")
    private String username;

    /** 初始空间角色：EDITOR 或 VIEWER */
    @NotBlank(message = "请选择成员角色")
    @Pattern(regexp = "EDITOR|VIEWER", message = "成员角色只能是 EDITOR 或 VIEWER")
    private String role;
}