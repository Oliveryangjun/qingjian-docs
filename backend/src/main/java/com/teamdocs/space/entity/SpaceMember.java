package com.teamdocs.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("space_member")
public class SpaceMember {

    /** 成员关系主键 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 空间主键 */
    private Long spaceId;
    /** 用户主键 */
    private Long userId;
    /** 空间角色：OWNER / EDITOR / VIEWER */
    private String role;
    /** 加入时间 */
    private LocalDateTime createdAt;
}