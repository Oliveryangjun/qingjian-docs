package com.qingjian.attachment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("attachment")
public class Attachment {

    /** 附件主键 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 所属空间主键 */
    private Long spaceId;
    /** 所属文档主键 */
    private Long docId;
    /** 上传时的原始文件名 */
    private String originalName;
    /** 落盘文件名，使用随机 UUID */
    private String storedName;
    /** 响应内容类型 */
    private String contentType;
    /** 文件字节数 */
    private Long fileSize;
    /** 上传人用户主键 */
    private Long uploadedBy;
    /** 上传时间 */
    private LocalDateTime createdAt;
    /** 逻辑删除标记：0 正常，1 已删除 */
    private Integer deleted;
}