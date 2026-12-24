package com.teamdocs.attachment;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    /** 附件本地存储目录 */
    private String uploadDir = "./data/uploads";
    /** 单个附件大小上限，单位字节 */
    private long maxFileSize = 10 * 1024 * 1024L;
}