package com.teamdocs.comment;

import com.teamdocs.comment.dto.CommentCreateDTO;
import com.teamdocs.comment.vo.CommentVO;

import java.util.List;

public interface CommentService {

    /** 查询文档评论，按时间正序。 */
    List<CommentVO> list(Long docId);

    /** 发表评论。 */
    CommentVO create(Long docId, CommentCreateDTO dto);

    /** 删除评论，仅作者、空间所有者或系统管理员可操作。 */
    void delete(Long commentId);
}