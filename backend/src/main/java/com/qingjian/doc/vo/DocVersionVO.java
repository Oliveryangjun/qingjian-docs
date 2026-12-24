package com.qingjian.doc.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DocVersionVO {

    /** 版本记录主键 */
    private Long id;
    /** 版本号 */
    private Integer versionNo;
    /** 该版本标题 */
    private String title;
    /** 变更类型：CREATE / EDIT / ROLLBACK */
    private String changeType;
    /** 变更说明 */
    private String changeNote;
    /** 操作人主键 */
    private Long createdBy;
    /** 操作人昵称 */
    private String createdByName;
    /** 保存时间 */
    private LocalDateTime createdAt;
    /** 正文字符数 */
    private Integer contentSize;
}