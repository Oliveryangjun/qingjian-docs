package com.qingjian.doc.vo;

/** 单篇文档导出结果：.md 字节流或带附件的 .zip 字节流。 */
public record DocExportFileVO(String filename, String contentType, byte[] content) {
}