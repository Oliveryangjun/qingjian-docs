package com.qingjian.doc.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DocSearchRow {

    /** 文档主键 */
    private Long id;
    /** 空间主键 */
    private Long spaceId;
    /** 标题 */
    private String title;
    /** 正文 */
    private String content;
    /** 更新时间 */
    private LocalDateTime updatedAt;
    /** 空间名称 */
    private String spaceName;
    /** 最后修改人昵称 */
    private String updatedByName;
}