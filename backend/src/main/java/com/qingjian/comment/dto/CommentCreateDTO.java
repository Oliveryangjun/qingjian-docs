package com.qingjian.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CommentCreateDTO {

    /** 评论内容 */
    @NotBlank(message = "评论内容不能为空")
    @Size(max = 2000, message = "评论内容不能超过 2000 个字符")
    private String content;

    /** 评论引用的正文选中片段，为空表示文档级评论 */
    @Size(max = 500, message = "引用的正文内容不能超过 500 个字符")
    private String quoteText;
}