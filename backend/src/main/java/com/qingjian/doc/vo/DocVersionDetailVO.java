package com.qingjian.doc.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DocVersionDetailVO extends DocVersionVO {

    /** 该版本完整 Markdown 正文 */
    private String content;
}