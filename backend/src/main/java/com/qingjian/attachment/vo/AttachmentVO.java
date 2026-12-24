package com.qingjian.attachment.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AttachmentVO {

    /** 附件主键 */
    private Long id;
    /** 所属文档主键 */
    private Long docId;
    /** 原始文件名 */
    private String originalName;
    /** 响应内容类型 */
    private String contentType;
    /** 文件字节数 */
    private Long size;
    /** 上传人用户主键 */
    private Long uploadedBy;
    /** 上传人昵称 */
    private String uploadedByName;
    /** 上传时间 */
    private LocalDateTime createdAt;
    /** 内联访问地址（图片可直接用于 Markdown） */
    private String url;
    /** 强制下载地址 */
    private String downloadUrl;
    /** 是否为图片 */
    private Boolean image;
}