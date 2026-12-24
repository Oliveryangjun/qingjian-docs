package com.qingjian.doc.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("doc")
public class Doc {

    /** 文档主键 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 所属空间主键 */
    private Long spaceId;
    /** 父文档主键，空表示根文档 */
    private Long parentId;
    /** 文档标题 */
    private String title;
    /** Markdown 正文 */
    private String content;
    /** 节点类型：0 普通文档，1 文件夹 */
    private Integer isFolder;
    /** 同级排序号，步长 1024 */
    private Integer sortOrder;
    /** 当前版本号，从 1 开始 */
    private Integer version;
    /** 创建人用户主键 */
    private Long createdBy;
    /** 最后修改人用户主键 */
    private Long updatedBy;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
    /** 逻辑删除标记：0 正常，1 已删除 */
    private Integer deleted;
}