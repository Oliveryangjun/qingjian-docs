package com.qingjian.comment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("doc_comment")
public class DocComment {

    /** 评论主键 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 文档主键 */
    private Long docId;
    /** 评论人用户主键 */
    private Long authorId;
    /** 评论正文 */
    private String content;
    /** 评论引用的正文选中片段 */
    private String quoteText;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
    /** 逻辑删除标记：0 正常，1 已删除 */
    private Integer deleted;
}