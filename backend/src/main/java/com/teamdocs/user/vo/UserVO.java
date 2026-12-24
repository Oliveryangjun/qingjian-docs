package com.teamdocs.user.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class UserVO {

    /** 用户主键 */
    private Long id;
    /** 登录名 */
    private String username;
    /** 展示昵称 */
    private String displayName;
    /** 系统角色：ADMIN / USER */
    private String systemRole;
    /** 是否启用 */
    private Boolean enabled;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 已分配的空间权限 */
    private List<UserPermissionVO> permissions = new ArrayList<>();
}