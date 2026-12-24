package com.qingjian.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("app_user")
public class AppUser {

    /** 用户主键 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 登录名，全局唯一 */
    private String username;
    /** BCrypt 密码摘要 */
    private String passwordHash;
    /** 展示昵称 */
    private String displayName;
    /** 系统角色：ADMIN 管理员，USER 普通成员 */
    private String systemRole;
    /** 状态：1 启用，0 停用 */
    private Integer status;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}