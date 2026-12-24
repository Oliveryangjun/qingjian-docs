package com.teamdocs.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SpaceSaveDTO {

    /** 空间名称 */
    @NotBlank(message = "请输入空间名称")
    @Size(max = 60, message = "空间名称不能超过 60 个字符")
    private String name;

    /** 空间简介 */
    @Size(max = 300, message = "空间简介不能超过 300 个字符")
    private String description;
}