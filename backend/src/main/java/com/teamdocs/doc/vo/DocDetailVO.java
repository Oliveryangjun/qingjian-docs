package com.teamdocs.doc.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class DocDetailVO {

    /** 文档主键 */
    private Long id;
    /** 所属空间主键 */
    private Long spaceId;
    /** 所属空间名称 */
    private String spaceName;
    /** 父文档主键 */
    private Long parentId;
    /** 文档标题 */
    private String title;
    /** 是否为文件夹 */
    private Boolean folder;
    /** Markdown 正文 */
    private String content;
    /** 当前版本号 */
    private Integer version;
    /** 同级排序号 */
    private Integer sortOrder;
    /** 创建人主键 */
    private Long createdBy;
    /** 创建人昵称 */
    private String createdByName;
    /** 最后修改人主键 */
    private Long updatedBy;
    /** 最后修改人昵称 */
    private String updatedByName;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
    /** 当前用户的空间角色 */
    private String role;
    /** 当前用户是否可编辑 */
    private Boolean editable;
    /** 未删除评论数 */
    private Long commentCount;
    /** 未删除附件数 */
    private Long attachmentCount;
    /** 从根文档到当前文档的路径 */
    private List<BreadcrumbVO> breadcrumbs;
}