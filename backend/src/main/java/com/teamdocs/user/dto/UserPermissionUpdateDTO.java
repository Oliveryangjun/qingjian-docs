package com.teamdocs.user.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class UserPermissionUpdateDTO {

    /** 系统角色：ADMIN 系统管理员 / USER 普通成员 */
    @NotBlank(message = "请选择系统角色")
    @Pattern(regexp = "ADMIN|USER", message = "系统角色不合法")
    private String systemRole;

    /** 空间权限列表；普通成员按列表覆盖分配，系统管理员可忽略 */
    @Valid
    @Size(max = 200, message = "一次最多分配 200 个空间")
    private List<UserPermissionDTO> permissions;
}