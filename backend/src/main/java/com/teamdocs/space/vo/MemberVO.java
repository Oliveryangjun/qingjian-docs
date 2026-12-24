package com.teamdocs.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MemberVO {

    /** 成员关系主键 */
    private Long id;
    /** 用户主键 */
    private Long userId;
    /** 登录名 */
    private String username;
    /** 展示昵称 */
    private String displayName;
    /** 空间角色：OWNER / EDITOR / VIEWER */
    private String role;
    /** 加入时间 */
    private LocalDateTime createdAt;
}