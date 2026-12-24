package com.teamdocs.comment.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CommentVO {

    /** 评论主键 */
    private Long id;
    /** 文档主键 */
    private Long docId;
    /** 评论人用户主键 */
    private Long authorId;
    /** 评论人昵称 */
    private String authorName;
    /** 评论内容 */
    private String content;
    /** 评论引用的正文选中片段 */
    private String quoteText;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 当前用户是否可删除该评论 */
    private Boolean canDelete;
}