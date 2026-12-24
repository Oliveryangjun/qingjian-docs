package com.teamdocs.comment;

import com.teamdocs.comment.dto.CommentCreateDTO;
import com.teamdocs.comment.vo.CommentVO;
import com.teamdocs.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping("/api/docs/{docId}/comments")
    public ApiResponse<List<CommentVO>> list(@PathVariable Long docId) {
        return ApiResponse.ok(commentService.list(docId));
    }

    @PostMapping("/api/docs/{docId}/comments")
    public ApiResponse<CommentVO> create(@PathVariable Long docId, @Valid @RequestBody CommentCreateDTO dto) {
        return ApiResponse.ok(commentService.create(docId, dto));
    }

    @DeleteMapping("/api/comments/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        commentService.delete(id);
        return ApiResponse.ok();
    }
}