package com.qingjian.doc.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DocCreateDTO {

    /** 父文档主键，空表示创建根文档 */
    private Long parentId;

    /** 文档标题，留空时使用“未命名文档”或“未命名文件夹” */
    @Size(max = 120, message = "文档标题不能超过 120 个字符")
    private String title;

    /** 是否创建为文件夹，true 时创建一个可容纳文档和子文件夹的目录节点 */
    private Boolean folder;
}