package com.teamdocs.doc.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class DocTreeVO {

    /** 文档主键 */
    private Long id;
    /** 父文档主键 */
    private Long parentId;
    /** 文档标题 */
    private String title;
    /** 是否为文件夹 */
    private Boolean folder;
    /** 当前版本号 */
    private Integer version;
    /** 同级排序号 */
    private Integer sortOrder;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
    /** 子文档列表 */
    private List<DocTreeVO> children = new ArrayList<>();
}