package com.qingjian.doc.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DocUpdateDTO {

    /** 文档标题 */
    @NotBlank(message = "文档标题不能为空")
    @Size(max = 120, message = "文档标题不能超过 120 个字符")
    private String title;

    /** Markdown 正文，允许为空字符串 */
    @NotNull(message = "文档正文不能为空对象")
    private String content;

    /** 客户端保存时持有的版本号，用于乐观锁冲突检测 */
    @NotNull(message = "缺少文档版本号")
    @Min(value = 1, message = "文档版本号不合法")
    private Integer version;
}