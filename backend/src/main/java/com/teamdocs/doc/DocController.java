package com.teamdocs.doc;

import com.teamdocs.common.ApiResponse;
import com.teamdocs.doc.dto.DocCreateDTO;
import com.teamdocs.doc.dto.DocMoveDTO;
import com.teamdocs.doc.dto.DocUpdateDTO;
import com.teamdocs.doc.dto.DocVersionDeleteDTO;
import com.teamdocs.doc.vo.DocDetailVO;
import com.teamdocs.doc.vo.DocExportFileVO;
import com.teamdocs.doc.vo.DocTreeVO;
import com.teamdocs.doc.vo.DocVersionDetailVO;
import com.teamdocs.doc.vo.DocVersionVO;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
public class DocController {

    private final DocService docService;

    public DocController(DocService docService) {
        this.docService = docService;
    }

    @GetMapping("/api/spaces/{spaceId}/docs")
    public ApiResponse<List<DocTreeVO>> tree(@PathVariable Long spaceId) {
        return ApiResponse.ok(docService.tree(spaceId));
    }

    @PostMapping("/api/spaces/{spaceId}/docs")
    public ApiResponse<DocDetailVO> create(@PathVariable Long spaceId,
                                           @Valid @RequestBody(required = false) DocCreateDTO dto) {
        return ApiResponse.ok(docService.create(spaceId, dto));
    }

    @PostMapping(value = "/api/spaces/{spaceId}/docs/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DocDetailVO> importDocument(@PathVariable Long spaceId,
                                                   @RequestParam(value = "parentId", required = false) Long parentId,
                                                   @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(docService.importDocument(spaceId, parentId, file));
    }

    @GetMapping("/api/docs/{id}")
    public ApiResponse<DocDetailVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(docService.detail(id));
    }

    @GetMapping("/api/docs/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        DocExportFileVO file = docService.export(id);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.content().length)
                .body(file.content());
    }

    @PutMapping("/api/docs/{id}")
    public ApiResponse<DocDetailVO> update(@PathVariable Long id, @Valid @RequestBody DocUpdateDTO dto) {
        return ApiResponse.ok(docService.update(id, dto));
    }

    @PutMapping("/api/docs/{id}/move")
    public ApiResponse<List<DocTreeVO>> move(@PathVariable Long id, @RequestBody DocMoveDTO dto) {
        return ApiResponse.ok(docService.move(id, dto));
    }

    @DeleteMapping("/api/docs/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        docService.delete(id);
        return ApiResponse.ok();
    }

    @GetMapping("/api/docs/{id}/versions")
    public ApiResponse<List<DocVersionVO>> versions(@PathVariable Long id) {
        return ApiResponse.ok(docService.versions(id));
    }

    @GetMapping("/api/docs/{id}/versions/{versionNo}")
    public ApiResponse<DocVersionDetailVO> versionDetail(@PathVariable Long id, @PathVariable Integer versionNo) {
        return ApiResponse.ok(docService.versionDetail(id, versionNo));
    }

    @DeleteMapping("/api/docs/{id}/versions")
    public ApiResponse<Integer> deleteVersions(@PathVariable Long id,
                                               @Valid @RequestBody DocVersionDeleteDTO dto) {
        return ApiResponse.ok(docService.deleteVersions(id, dto.getVersionNos()));
    }

    @PostMapping("/api/docs/{id}/versions/{versionNo}/rollback")
    public ApiResponse<DocDetailVO> rollback(@PathVariable Long id, @PathVariable Integer versionNo) {
        return ApiResponse.ok(docService.rollback(id, versionNo));
    }
}