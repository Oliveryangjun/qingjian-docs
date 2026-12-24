package com.qingjian.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UserPermissionDTO {

    /** 空间主键 */
    @NotNull(message = "请选择空间")
    private Long spaceId;

    /** 空间角色：EDITOR 编辑者 / VIEWER 只读成员 */
    @NotBlank(message = "请选择空间角色")
    @Pattern(regexp = "EDITOR|VIEWER", message = "空间角色仅支持编辑者或只读成员")
    private String role;
}