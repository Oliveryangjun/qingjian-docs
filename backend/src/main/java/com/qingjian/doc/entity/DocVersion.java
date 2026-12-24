package com.qingjian.doc.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("doc_version")
public class DocVersion {

    /** 版本记录主键 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 文档主键 */
    private Long docId;
    /** 文档版本号 */
    private Integer versionNo;
    /** 该版本标题快照 */
    private String title;
    /** 该版本正文快照 */
    private String content;
    /** 变更类型：CREATE / EDIT / ROLLBACK */
    private String changeType;
    /** 变更说明 */
    private String changeNote;
    /** 操作人用户主键 */
    private Long createdBy;
    /** 创建时间 */
    private LocalDateTime createdAt;
}