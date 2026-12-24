package com.teamdocs.user.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class UserCreateDTO {

    /** 登录名，3-32 位字母、数字或下划线 */
    @NotBlank(message = "请输入用户名")
    @Pattern(regexp = "^[A-Za-z0-9_]{3,32}$", message = "用户名需为 3-32 位字母、数字或下划线")
    private String username;

    /** 展示昵称 */
    @NotBlank(message = "请输入姓名")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String displayName;

    /** 初始密码，至少 6 位 */
    @NotBlank(message = "请输入初始密码")
    @Size(min = 6, max = 64, message = "密码长度需为 6-64 位")
    private String password;

    /** 系统角色：ADMIN 或 USER */
    @NotBlank(message = "请选择系统角色")
    @Pattern(regexp = "ADMIN|USER", message = "系统角色不合法")
    private String systemRole;

    /** 创建普通成员时可直接分配空间权限 */
    @Valid
    @Size(max = 200, message = "一次最多分配 200 个空间")
    private List<UserPermissionDTO> permissions;
}