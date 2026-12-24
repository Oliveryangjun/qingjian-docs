package com.teamdocs.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("doc_space")
public class Space {

    /** 空间主键 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 空间名称 */
    private String name;
    /** 空间简介 */
    private String description;
    /** 所有者用户主键 */
    private Long ownerId;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}