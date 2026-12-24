package com.qingjian.comment;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.qingjian.comment.dto.CommentCreateDTO;
import com.qingjian.comment.entity.DocComment;
import com.qingjian.comment.mapper.DocCommentMapper;
import com.qingjian.comment.vo.CommentVO;
import com.qingjian.common.AuthContext;
import com.qingjian.common.BizException;
import com.qingjian.common.CurrentUser;
import com.qingjian.doc.entity.Doc;
import com.qingjian.doc.mapper.DocMapper;
import com.qingjian.space.SpaceAccessService;
import com.qingjian.user.entity.AppUser;
import com.qingjian.user.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CommentServiceImpl implements CommentService {

    private final DocCommentMapper commentMapper;
    private final DocMapper docMapper;
    private final UserMapper userMapper;
    private final SpaceAccessService accessService;

    public CommentServiceImpl(DocCommentMapper commentMapper, DocMapper docMapper, UserMapper userMapper,
                              SpaceAccessService accessService) {
        this.commentMapper = commentMapper;
        this.docMapper = docMapper;
        this.userMapper = userMapper;
        this.accessService = accessService;
    }

    @Override
    public List<CommentVO> list(Long docId) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        String role = accessService.requireMember(doc.getSpaceId(), user);
        List<DocComment> comments = commentMapper.selectList(Wrappers.<DocComment>lambdaQuery()
                .eq(DocComment::getDocId, docId).eq(DocComment::getDeleted, 0)
                .orderByAsc(DocComment::getCreatedAt).orderByAsc(DocComment::getId));
        Map<Long, AppUser> users = loadUsers(comments.stream().map(DocComment::getAuthorId).toList());
        return comments.stream().map(comment -> toVO(comment, user, role, users)).toList();
    }

    @Override
    public CommentVO create(Long docId, CommentCreateDTO dto) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        String role = accessService.requireEditor(doc.getSpaceId(), user);
        LocalDateTime now = LocalDateTime.now();
        DocComment comment = new DocComment();
        comment.setDocId(docId);
        comment.setAuthorId(user.id());
        comment.setContent(dto.getContent().trim());
        String quoteText = dto.getQuoteText() == null ? null : dto.getQuoteText().trim();
        comment.setQuoteText(quoteText == null || quoteText.isEmpty() ? null : quoteText);
        comment.setCreatedAt(now);
        comment.setUpdatedAt(now);
        comment.setDeleted(0);
        commentMapper.insert(comment);
        return buildCreatedVO(comment, user, role);
    }

    @Override
    public void delete(Long commentId) {
        CurrentUser user = AuthContext.require();
        DocComment comment = commentMapper.selectById(commentId);
        if (comment == null || comment.getDeleted() != null && comment.getDeleted() == 1) {
            throw BizException.notFound("评论不存在或已被删除");
        }
        Doc doc = requireDoc(comment.getDocId());
        String role = accessService.requireMember(doc.getSpaceId(), user);
        boolean allowed = user.id().equals(comment.getAuthorId()) || "OWNER".equals(role);
        if (!allowed) {
            throw BizException.forbidden("只能删除自己的评论");
        }
        comment.setDeleted(1);
        comment.setUpdatedAt(LocalDateTime.now());
        commentMapper.updateById(comment);
    }

    private Doc requireDoc(Long docId) {
        Doc doc = docMapper.selectById(docId);
        if (doc == null || doc.getDeleted() != null && doc.getDeleted() == 1) {
            throw BizException.notFound("文档不存在或已被删除");
        }
        return doc;
    }

    private CommentVO toVO(DocComment comment, CurrentUser current, String role, Map<Long, AppUser> users) {
        CommentVO vo = new CommentVO();
        vo.setId(comment.getId());
        vo.setDocId(comment.getDocId());
        vo.setAuthorId(comment.getAuthorId());
        AppUser author = users.get(comment.getAuthorId());
        vo.setAuthorName(author == null ? "未知用户" : author.getDisplayName());
        vo.setContent(comment.getContent());
        vo.setQuoteText(comment.getQuoteText());
        vo.setCreatedAt(comment.getCreatedAt());
        vo.setCanDelete(current.id().equals(comment.getAuthorId()) || "OWNER".equals(role));
        return vo;
    }

    private Map<Long, AppUser> loadUsers(List<Long> userIds) {
        Set<Long> distinct = userIds.stream().collect(Collectors.toSet());
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(AppUser::getId, Function.identity()));
    }

    private CommentVO buildCreatedVO(DocComment comment, CurrentUser user, String role) {
        CommentVO vo = new CommentVO();
        vo.setId(comment.getId());
        vo.setDocId(comment.getDocId());
        vo.setAuthorId(user.id());
        vo.setAuthorName(user.displayName());
        vo.setContent(comment.getContent());
        vo.setQuoteText(comment.getQuoteText());
        vo.setCreatedAt(comment.getCreatedAt());
        vo.setCanDelete(true);
        return vo;
    }
}