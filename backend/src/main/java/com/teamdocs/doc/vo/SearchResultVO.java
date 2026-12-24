package com.teamdocs.doc.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SearchResultVO {

    /** 文档主键 */
    private Long docId;
    /** 所属空间主键 */
    private Long spaceId;
    /** 所属空间名称 */
    private String spaceName;
    /** 文档标题 */
    private String title;
    /** 正文命中片段 */
    private String snippet;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
    /** 最后修改人昵称 */
    private String updatedByName;
}