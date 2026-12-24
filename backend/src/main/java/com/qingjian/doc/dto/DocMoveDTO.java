package com.qingjian.doc.dto;

import lombok.Data;

@Data
public class DocMoveDTO {

    /** 目标父文档主键，空表示移动到根级 */
    private Long parentId;

    /** 插入到该兄弟文档之前，与 afterId 二选一 */
    private Long beforeId;

    /** 插入到该兄弟文档之后，与 beforeId 二选一 */
    private Long afterId;
}