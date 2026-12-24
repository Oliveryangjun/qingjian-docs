package com.qingjian.attachment;

import com.qingjian.attachment.vo.AttachmentVO;
import com.qingjian.common.ApiResponse;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @GetMapping("/docs/{docId}/attachments")
    public ApiResponse<List<AttachmentVO>> list(@PathVariable Long docId) {
        return ApiResponse.ok(attachmentService.list(docId));
    }

    @PostMapping("/docs/{docId}/attachments")
    public ApiResponse<AttachmentVO> upload(@PathVariable Long docId, @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(attachmentService.upload(docId, file));
    }

    @GetMapping("/attachments/{id}/content")
    public ResponseEntity<Resource> content(@PathVariable Long id) {
        return attachmentService.content(id, false);
    }

    @GetMapping("/attachments/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        return attachmentService.content(id, true);
    }

    @DeleteMapping("/attachments/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        attachmentService.delete(id);
        return ApiResponse.ok();
    }
}