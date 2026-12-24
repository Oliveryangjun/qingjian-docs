package com.teamdocs.space.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SpaceVO {

    /** 空间主键 */
    private Long id;
    /** 空间名称 */
    private String name;
    /** 空间简介 */
    private String description;
    /** 所有者用户主键 */
    private Long ownerId;
    /** 所有者展示昵称 */
    private String ownerName;
    /** 当前用户在该空间的角色 */
    private String role;
    /** 成员数量 */
    private Long memberCount;
    /** 未删除文档数量 */
    private Long docCount;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}