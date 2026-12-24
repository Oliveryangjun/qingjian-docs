package com.qingjian.doc.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class DocVersionDeleteDTO {

    /** 要删除的历史版本号列表 */
    @NotEmpty(message = "请选择要删除的历史版本")
    private List<Integer> versionNos;
}