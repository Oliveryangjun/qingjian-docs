package com.qingjian.doc;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.qingjian.attachment.entity.Attachment;
import com.qingjian.attachment.mapper.AttachmentMapper;
import com.qingjian.comment.entity.DocComment;
import com.qingjian.comment.mapper.DocCommentMapper;
import com.qingjian.common.AuthContext;
import com.qingjian.common.BizException;
import com.qingjian.common.CurrentUser;
import com.qingjian.doc.dto.DocCreateDTO;
import com.qingjian.doc.dto.DocMoveDTO;
import com.qingjian.doc.dto.DocUpdateDTO;
import com.qingjian.doc.entity.Doc;
import com.qingjian.doc.entity.DocVersion;
import com.qingjian.doc.mapper.DocMapper;
import com.qingjian.doc.mapper.DocVersionMapper;
import com.qingjian.doc.vo.BreadcrumbVO;
import com.qingjian.doc.vo.DocDetailVO;
import com.qingjian.doc.vo.DocExportFileVO;
import com.qingjian.doc.vo.DocSearchRow;
import com.qingjian.doc.vo.DocTreeVO;
import com.qingjian.doc.vo.DocVersionDetailVO;
import com.qingjian.doc.vo.DocVersionVO;
import com.qingjian.doc.vo.SearchResultVO;
import com.qingjian.space.SpaceAccessService;
import com.qingjian.space.entity.Space;
import com.qingjian.space.mapper.SpaceMapper;
import com.qingjian.user.entity.AppUser;
import com.qingjian.user.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DocServiceImpl implements DocService {

    private static final int SORT_STEP = 1024;

    private final DocMapper docMapper;
    private final DocVersionMapper versionMapper;
    private final DocCommentMapper commentMapper;
    private final AttachmentMapper attachmentMapper;
    private final SpaceMapper spaceMapper;
    private final UserMapper userMapper;
    private final SpaceAccessService accessService;
    private final DocContentParser contentParser;
    private final DocExportService docExportService;

    public DocServiceImpl(DocMapper docMapper, DocVersionMapper versionMapper, DocCommentMapper commentMapper,
                          AttachmentMapper attachmentMapper, SpaceMapper spaceMapper, UserMapper userMapper,
                          SpaceAccessService accessService, DocContentParser contentParser,
                          DocExportService docExportService) {
        this.docMapper = docMapper;
        this.versionMapper = versionMapper;
        this.commentMapper = commentMapper;
        this.attachmentMapper = attachmentMapper;
        this.spaceMapper = spaceMapper;
        this.userMapper = userMapper;
        this.accessService = accessService;
        this.contentParser = contentParser;
        this.docExportService = docExportService;
    }

    @Override
    public List<DocTreeVO> tree(Long spaceId) {
        CurrentUser user = AuthContext.require();
        accessService.requireMember(spaceId, user);
        return buildTree(spaceId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocDetailVO create(Long spaceId, DocCreateDTO dto) {
        CurrentUser user = AuthContext.require();
        accessService.requireEditor(spaceId, user);
        Long parentId = dto == null ? null : dto.getParentId();
        if (parentId != null) {
            requireParentInSpace(parentId, spaceId);
        }
        boolean folder = dto != null && Boolean.TRUE.equals(dto.getFolder());
        String title = resolveTitle(dto == null ? null : dto.getTitle(), folder);
        int sortOrder = nextSortOrder(spaceId, parentId);
        Doc doc = buildNewDoc(spaceId, parentId, title, sortOrder, user.id(), folder);
        docMapper.insert(doc);
        insertVersion(doc, "CREATE", folder ? "创建文件夹" : "创建文档", user.id(), doc.getCreatedAt());
        docExportService.syncAll();
        return detail(doc.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocDetailVO importDocument(Long spaceId, Long parentId, MultipartFile file) {
        CurrentUser user = AuthContext.require();
        accessService.requireEditor(spaceId, user);
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("请选择要导入的文件");
        }
        if (parentId != null) {
            requireParentInSpace(parentId, spaceId);
        }
        DocContentParser.ParsedDocument parsed = contentParser.parse(file.getOriginalFilename(), file);
        int sortOrder = nextSortOrder(spaceId, parentId);
        String title = resolveTitle(parsed.title(), false);
        if (title.length() > 120) {
            title = title.substring(0, 120).trim();
        }
        Doc doc = buildNewDoc(spaceId, parentId, title, sortOrder, user.id(), false);
        doc.setContent(parsed.content() == null ? "" : parsed.content());
        docMapper.insert(doc);
        insertVersion(doc, "IMPORT", "导入文档", user.id(), doc.getCreatedAt());
        docExportService.syncAll();
        return detail(doc.getId());
    }

    @Override
    public DocExportFileVO export(Long docId) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireMember(doc.getSpaceId(), user);
        DocExportService.ExportPackage exportPackage = docExportService.buildExportPackage(doc);
        return new DocExportFileVO(exportPackage.filename(), exportPackage.contentType(), exportPackage.content());
    }

    @Override
    public DocDetailVO detail(Long docId) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        String role = accessService.requireMember(doc.getSpaceId(), user);
        return toDetailVO(doc, role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocDetailVO update(Long docId, DocUpdateDTO dto) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireEditor(doc.getSpaceId(), user);
        String title = dto.getTitle().trim();
        String content = isFolder(doc) ? doc.getContent() : dto.getContent();
        if (title.equals(doc.getTitle()) && content.equals(doc.getContent())) {
            return detail(docId);
        }
        LocalDateTime now = LocalDateTime.now();
        int newVersion = doc.getVersion() + 1;
        int rows = docMapper.updateContentWithVersion(docId, title, content, newVersion,
                dto.getVersion(), user.id(), now);
        if (rows == 0) {
            throw buildConflict(docId);
        }
        DocVersion version = buildVersion(docId, newVersion, title, content,
                isFolder(doc) ? "RENAME" : "EDIT", "", user.id(), now);
        versionMapper.insert(version);
        docExportService.syncAll();
        return detail(docId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<DocTreeVO> move(Long docId, DocMoveDTO dto) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireEditor(doc.getSpaceId(), user);
        validateMoveTarget(doc, dto);
        Long parentId = dto.getParentId();
        if (parentId != null && isSelfOrDescendant(parentId, docId)) {
            throw BizException.badRequest("不能将文档移动到自身或其子文档下");
        }
        LocalDateTime now = LocalDateTime.now();
        List<Long> orderedIds = orderSiblingIds(doc, parentId, dto);
        applySortOrder(orderedIds, doc, parentId, now);
        docExportService.syncAll();
        return buildTree(doc.getSpaceId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long docId) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireEditor(doc.getSpaceId(), user);
        List<Long> subtreeIds = collectSubtreeIds(doc);
        LocalDateTime now = LocalDateTime.now();
        docMapper.softDeleteByIds(subtreeIds, user.id(), now);
        commentMapper.update(null, Wrappers.<DocComment>lambdaUpdate()
                .set(DocComment::getDeleted, 1).set(DocComment::getUpdatedAt, now)
                .in(DocComment::getDocId, subtreeIds));
        attachmentMapper.update(null, Wrappers.<Attachment>lambdaUpdate()
                .set(Attachment::getDeleted, 1).in(Attachment::getDocId, subtreeIds));
        docExportService.syncAll();
    }

    @Override
    public List<DocVersionVO> versions(Long docId) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireMember(doc.getSpaceId(), user);
        List<DocVersion> versions = versionMapper.selectList(Wrappers.<DocVersion>lambdaQuery()
                .eq(DocVersion::getDocId, docId).orderByDesc(DocVersion::getVersionNo));
        Map<Long, AppUser> users = loadUsers(versions.stream().map(DocVersion::getCreatedBy).toList());
        return versions.stream().map(v -> fillVersionVO(new DocVersionVO(), v, users)).toList();
    }

    @Override
    public DocVersionDetailVO versionDetail(Long docId, Integer versionNo) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireMember(doc.getSpaceId(), user);
        DocVersion version = requireVersion(docId, versionNo);
        DocVersionDetailVO vo = fillVersionVO(new DocVersionDetailVO(), version, loadUsers(List.of(version.getCreatedBy())));
        vo.setContent(version.getContent());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocDetailVO rollback(Long docId, Integer versionNo) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireEditor(doc.getSpaceId(), user);
        DocVersion target = requireVersion(docId, versionNo);
        if (target.getTitle().equals(doc.getTitle()) && target.getContent().equals(doc.getContent())) {
            return detail(docId);
        }
        LocalDateTime now = LocalDateTime.now();
        int newVersion = doc.getVersion() + 1;
        int rows = docMapper.updateContentWithVersion(docId, target.getTitle(), target.getContent(),
                newVersion, doc.getVersion(), user.id(), now);
        if (rows == 0) {
            throw buildConflict(docId);
        }
        versionMapper.insert(buildVersion(docId, newVersion, target.getTitle(), target.getContent(),
                "ROLLBACK", "回滚至 v" + versionNo, user.id(), now));
        docExportService.syncAll();
        return detail(docId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteVersions(Long docId, List<Integer> versionNos) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireEditor(doc.getSpaceId(), user);
        List<Integer> targets = versionNos.stream()
                .filter(java.util.Objects::nonNull)
                .filter(versionNo -> !versionNo.equals(doc.getVersion()))
                .distinct()
                .toList();
        if (targets.isEmpty()) {
            throw BizException.badRequest("当前版本不可删除");
        }
        return versionMapper.delete(Wrappers.<DocVersion>lambdaQuery()
                .eq(DocVersion::getDocId, docId)
                .in(DocVersion::getVersionNo, targets)
                .ne(DocVersion::getVersionNo, doc.getVersion()));
    }

    @Override
    public List<SearchResultVO> search(String searchText, Long spaceId) {
        CurrentUser user = AuthContext.require();
        String text = searchText == null ? "" : searchText.trim();
        if (text.isEmpty()) {
            throw BizException.badRequest("请输入搜索内容");
        }
        if (text.length() > 80) {
            throw BizException.badRequest("搜索内容不能超过 80 个字符");
        }
        if (spaceId != null) {
            accessService.requireMember(spaceId, user);
        }
        return docMapper.searchDocs(text, spaceId, user.id(), user.isAdmin()).stream()
                .map(row -> toSearchResult(row, text)).toList();
    }

    private List<DocTreeVO> buildTree(Long spaceId) {
        List<Doc> docs = docMapper.selectList(Wrappers.<Doc>lambdaQuery()
                .eq(Doc::getSpaceId, spaceId).eq(Doc::getDeleted, 0)
                .orderByAsc(Doc::getSortOrder).orderByAsc(Doc::getId));
        Map<Long, DocTreeVO> nodes = new LinkedHashMap<>();
        for (Doc doc : docs) {
            nodes.put(doc.getId(), toTreeVO(doc));
        }
        List<DocTreeVO> roots = new ArrayList<>();
        for (Doc doc : docs) {
            DocTreeVO node = nodes.get(doc.getId());
            DocTreeVO parent = doc.getParentId() == null ? null : nodes.get(doc.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private DocDetailVO toDetailVO(Doc doc, String role) {
        DocDetailVO vo = new DocDetailVO();
        vo.setId(doc.getId());
        vo.setSpaceId(doc.getSpaceId());
        vo.setParentId(doc.getParentId());
        vo.setTitle(doc.getTitle());
        vo.setFolder(isFolder(doc));
        vo.setContent(doc.getContent());
        vo.setVersion(doc.getVersion());
        vo.setSortOrder(doc.getSortOrder());
        vo.setCreatedBy(doc.getCreatedBy());
        vo.setUpdatedBy(doc.getUpdatedBy());
        vo.setCreatedAt(doc.getCreatedAt());
        vo.setUpdatedAt(doc.getUpdatedAt());
        vo.setRole(role);
        vo.setEditable(accessService.canEdit(role));
        Space space = spaceMapper.selectById(doc.getSpaceId());
        vo.setSpaceName(space == null ? "" : space.getName());
        Map<Long, AppUser> users = loadUsers(List.of(doc.getCreatedBy(), doc.getUpdatedBy()));
        vo.setCreatedByName(displayName(users, doc.getCreatedBy()));
        vo.setUpdatedByName(displayName(users, doc.getUpdatedBy()));
        vo.setCommentCount(commentMapper.selectCount(Wrappers.<DocComment>lambdaQuery()
                .eq(DocComment::getDocId, doc.getId()).eq(DocComment::getDeleted, 0)));
        vo.setAttachmentCount(attachmentMapper.selectCount(Wrappers.<Attachment>lambdaQuery()
                .eq(Attachment::getDocId, doc.getId()).eq(Attachment::getDeleted, 0)));
        vo.setBreadcrumbs(buildBreadcrumbs(doc));
        return vo;
    }

    private List<BreadcrumbVO> buildBreadcrumbs(Doc doc) {
        List<BreadcrumbVO> crumbs = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Doc cursor = doc;
        while (cursor != null && visited.add(cursor.getId())) {
            crumbs.add(new BreadcrumbVO(cursor.getId(), cursor.getTitle(), isFolder(cursor)));
            cursor = cursor.getParentId() == null ? null : docMapper.selectById(cursor.getParentId());
        }
        Collections.reverse(crumbs);
        return crumbs;
    }

    private Doc requireDoc(Long docId) {
        Doc doc = docMapper.selectById(docId);
        if (doc == null || doc.getDeleted() != null && doc.getDeleted() == 1) {
            throw BizException.notFound("文档不存在或已被删除");
        }
        return doc;
    }

    private void requireParentInSpace(Long parentId, Long spaceId) {
        Doc parent = requireDoc(parentId);
        if (!spaceId.equals(parent.getSpaceId())) {
            throw BizException.badRequest("父文档不属于当前空间");
        }
    }

    private String resolveTitle(String rawTitle, boolean folder) {
        if (rawTitle == null || rawTitle.trim().isEmpty()) {
            return folder ? "未命名文件夹" : "未命名文档";
        }
        return rawTitle.trim();
    }

    private boolean isFolder(Doc doc) {
        return doc != null && doc.getIsFolder() != null && doc.getIsFolder() == 1;
    }

    private int nextSortOrder(Long spaceId, Long parentId) {
        List<Doc> last = docMapper.selectList(Wrappers.<Doc>lambdaQuery()
                .eq(Doc::getSpaceId, spaceId).eq(Doc::getDeleted, 0)
                .eq(parentId != null, Doc::getParentId, parentId)
                .isNull(parentId == null, Doc::getParentId)
                .orderByDesc(Doc::getSortOrder).last("LIMIT 1"));
        if (last.isEmpty()) {
            return SORT_STEP;
        }
        return last.get(0).getSortOrder() + SORT_STEP;
    }

    private Doc buildNewDoc(Long spaceId, Long parentId, String title, int sortOrder, Long userId, boolean folder) {
        LocalDateTime now = LocalDateTime.now();
        Doc doc = new Doc();
        doc.setSpaceId(spaceId);
        doc.setParentId(parentId);
        doc.setTitle(title);
        doc.setContent("");
        doc.setIsFolder(folder ? 1 : 0);
        doc.setSortOrder(sortOrder);
        doc.setVersion(1);
        doc.setCreatedBy(userId);
        doc.setUpdatedBy(userId);
        doc.setCreatedAt(now);
        doc.setUpdatedAt(now);
        doc.setDeleted(0);
        return doc;
    }

    private void insertVersion(Doc doc, String changeType, String note, Long userId, LocalDateTime now) {
        versionMapper.insert(buildVersion(doc.getId(), doc.getVersion(), doc.getTitle(), doc.getContent(),
                changeType, note, userId, now));
    }

    private DocVersion buildVersion(Long docId, int versionNo, String title, String content,
                                    String changeType, String note, Long userId, LocalDateTime now) {
        DocVersion version = new DocVersion();
        version.setDocId(docId);
        version.setVersionNo(versionNo);
        version.setTitle(title);
        version.setContent(content);
        version.setChangeType(changeType);
        version.setChangeNote(note == null ? "" : note);
        version.setCreatedBy(userId);
        version.setCreatedAt(now);
        return version;
    }

    private DocVersion requireVersion(Long docId, Integer versionNo) {
        DocVersion version = versionMapper.selectOne(Wrappers.<DocVersion>lambdaQuery()
                .eq(DocVersion::getDocId, docId).eq(DocVersion::getVersionNo, versionNo));
        if (version == null) {
            throw BizException.notFound("历史版本不存在");
        }
        return version;
    }

    private BizException buildConflict(Long docId) {
        Doc latest = docMapper.selectById(docId);
        if (latest == null || latest.getDeleted() != null && latest.getDeleted() == 1) {
            return BizException.notFound("文档不存在或已被删除");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("currentVersion", latest.getVersion());
        data.put("updatedByName", displayName(loadUsers(List.of(latest.getUpdatedBy())), latest.getUpdatedBy()));
        data.put("updatedAt", latest.getUpdatedAt() == null ? "" : latest.getUpdatedAt().toString());
        return BizException.conflict("文档已被其他成员更新，请先处理冲突", data);
    }

    private void validateMoveTarget(Doc doc, DocMoveDTO dto) {
        if (dto.getBeforeId() != null && dto.getAfterId() != null) {
            throw BizException.badRequest("beforeId 与 afterId 不能同时传入");
        }
        if (dto.getParentId() != null) {
            if (dto.getParentId().equals(doc.getId())) {
                throw BizException.badRequest("不能将文档移动到自身下");
            }
            Doc parent = requireDoc(dto.getParentId());
            if (!doc.getSpaceId().equals(parent.getSpaceId())) {
                throw BizException.badRequest("目标父文档不属于当前空间");
            }
        }
    }

    private boolean isSelfOrDescendant(Long candidateId, Long movedDocId) {
        Set<Long> visited = new HashSet<>();
        Doc cursor = docMapper.selectById(candidateId);
        while (cursor != null && visited.add(cursor.getId())) {
            if (movedDocId.equals(cursor.getId())) {
                return true;
            }
            cursor = cursor.getParentId() == null ? null : docMapper.selectById(cursor.getParentId());
        }
        return false;
    }

    private List<Long> orderSiblingIds(Doc moved, Long parentId, DocMoveDTO dto) {
        List<Doc> siblings = docMapper.selectList(Wrappers.<Doc>lambdaQuery()
                .eq(Doc::getSpaceId, moved.getSpaceId()).eq(Doc::getDeleted, 0)
                .eq(parentId != null, Doc::getParentId, parentId)
                .isNull(parentId == null, Doc::getParentId)
                .ne(Doc::getId, moved.getId())
                .orderByAsc(Doc::getSortOrder).orderByAsc(Doc::getId));
        List<Long> ids = siblings.stream().map(Doc::getId).collect(Collectors.toCollection(ArrayList::new));
        if (dto.getBeforeId() == null && dto.getAfterId() == null) {
            ids.add(moved.getId());
            return ids;
        }
        Long anchorId = dto.getBeforeId() != null ? dto.getBeforeId() : dto.getAfterId();
        int index = ids.indexOf(anchorId);
        if (index < 0) {
            throw BizException.badRequest("目标位置不存在或不属于同一级");
        }
        ids.add(dto.getBeforeId() != null ? index : index + 1, moved.getId());
        return ids;
    }

    private void applySortOrder(List<Long> orderedIds, Doc moved, Long parentId, LocalDateTime now) {
        for (int i = 0; i < orderedIds.size(); i++) {
            Long id = orderedIds.get(i);
            int sortOrder = (i + 1) * SORT_STEP;
            if (id.equals(moved.getId())) {
                docMapper.updatePosition(id, parentId, sortOrder, now);
                continue;
            }
            Doc sibling = docMapper.selectById(id);
            if (sibling != null && (sibling.getSortOrder() == null || sibling.getSortOrder() != sortOrder)) {
                docMapper.updatePosition(id, sibling.getParentId(), sortOrder, now);
            }
        }
    }

    private List<Long> collectSubtreeIds(Doc root) {
        List<Doc> docs = docMapper.selectList(Wrappers.<Doc>lambdaQuery()
                .eq(Doc::getSpaceId, root.getSpaceId()).eq(Doc::getDeleted, 0));
        Map<Long, List<Long>> children = new HashMap<>();
        for (Doc doc : docs) {
            if (doc.getParentId() != null) {
                children.computeIfAbsent(doc.getParentId(), k -> new ArrayList<>()).add(doc.getId());
            }
        }
        List<Long> result = new ArrayList<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(root.getId());
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            result.add(current);
            queue.addAll(children.getOrDefault(current, List.of()));
        }
        return result;
    }

    private DocTreeVO toTreeVO(Doc doc) {
        DocTreeVO vo = new DocTreeVO();
        vo.setId(doc.getId());
        vo.setParentId(doc.getParentId());
        vo.setTitle(doc.getTitle());
        vo.setFolder(isFolder(doc));
        vo.setVersion(doc.getVersion());
        vo.setSortOrder(doc.getSortOrder());
        vo.setUpdatedAt(doc.getUpdatedAt());
        return vo;
    }

    private <T extends DocVersionVO> T fillVersionVO(T vo, DocVersion version, Map<Long, AppUser> users) {
        vo.setId(version.getId());
        vo.setVersionNo(version.getVersionNo());
        vo.setTitle(version.getTitle());
        vo.setChangeType(version.getChangeType());
        vo.setChangeNote(version.getChangeNote());
        vo.setCreatedBy(version.getCreatedBy());
        vo.setCreatedByName(displayName(users, version.getCreatedBy()));
        vo.setCreatedAt(version.getCreatedAt());
        vo.setContentSize(version.getContent() == null ? 0 : version.getContent().length());
        return vo;
    }

    private Map<Long, AppUser> loadUsers(List<Long> userIds) {
        Set<Long> distinct = userIds.stream().filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(AppUser::getId, Function.identity()));
    }

    private String displayName(Map<Long, AppUser> users, Long userId) {
        AppUser user = users.get(userId);
        return user == null ? "未知用户" : user.getDisplayName();
    }

    private SearchResultVO toSearchResult(DocSearchRow row, String text) {
        SearchResultVO vo = new SearchResultVO();
        vo.setDocId(row.getId());
        vo.setSpaceId(row.getSpaceId());
        vo.setSpaceName(row.getSpaceName());
        vo.setTitle(row.getTitle());
        vo.setSnippet(buildSnippet(row.getContent(), text));
        vo.setUpdatedAt(row.getUpdatedAt());
        vo.setUpdatedByName(row.getUpdatedByName());
        return vo;
    }

    private String buildSnippet(String content, String text) {
        String plain = markdownToPlain(content);
        if (plain.isEmpty()) {
            return "（空白文档）";
        }
        int index = plain.toLowerCase().indexOf(text.toLowerCase());
        int start = index < 0 ? 0 : Math.max(0, index - 36);
        int end = Math.min(plain.length(), start + 130);
        String snippet = plain.substring(start, end).trim();
        if (start > 0) {
            snippet = "…" + snippet;
        }
        if (end < plain.length()) {
            snippet = snippet + "…";
        }
        return snippet;
    }

    private String markdownToPlain(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        String plain = markdown
                .replaceAll("```[\\s\\S]*?```", " ")
                .replaceAll("!\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
                .replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
                .replaceAll("[#>*_`~|\\-]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return plain;
    }
}