package com.teamdocs.attachment;

import com.teamdocs.attachment.vo.AttachmentVO;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AttachmentService {

    /** 查询文档下的有效附件。 */
    List<AttachmentVO> list(Long docId);

    /** 上传附件到文档所属空间。 */
    AttachmentVO upload(Long docId, MultipartFile file);

    /** 逻辑删除附件并清理磁盘文件。 */
    void delete(Long attachmentId);

    /** 读取附件内容，download=true 时强制下载。 */
    ResponseEntity<Resource> content(Long attachmentId, boolean download);

    /** 删除落盘文件，失败仅记录日志。 */
    void deleteStoredFileQuietly(String storedName);
}