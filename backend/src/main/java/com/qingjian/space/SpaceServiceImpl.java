package com.qingjian.space;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.qingjian.attachment.AttachmentService;
import com.qingjian.attachment.entity.Attachment;
import com.qingjian.attachment.mapper.AttachmentMapper;
import com.qingjian.comment.entity.DocComment;
import com.qingjian.comment.mapper.DocCommentMapper;
import com.qingjian.common.AuthContext;
import com.qingjian.common.BizException;
import com.qingjian.common.CurrentUser;
import com.qingjian.doc.DocExportService;
import com.qingjian.doc.entity.Doc;
import com.qingjian.doc.entity.DocVersion;
import com.qingjian.doc.mapper.DocMapper;
import com.qingjian.doc.mapper.DocVersionMapper;
import com.qingjian.space.dto.MemberAddDTO;
import com.qingjian.space.dto.MemberRoleDTO;
import com.qingjian.space.dto.SpaceSaveDTO;
import com.qingjian.space.entity.Space;
import com.qingjian.space.entity.SpaceMember;
import com.qingjian.space.mapper.SpaceMapper;
import com.qingjian.space.mapper.SpaceMemberMapper;
import com.qingjian.space.vo.MemberVO;
import com.qingjian.space.vo.SpaceVO;
import com.qingjian.user.entity.AppUser;
import com.qingjian.user.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SpaceServiceImpl implements SpaceService {

    private final SpaceMapper spaceMapper;
    private final SpaceMemberMapper memberMapper;
    private final UserMapper userMapper;
    private final DocMapper docMapper;
    private final DocVersionMapper versionMapper;
    private final DocCommentMapper commentMapper;
    private final AttachmentMapper attachmentMapper;
    private final SpaceAccessService accessService;
    private final AttachmentService attachmentService;
    private final DocExportService docExportService;

    public SpaceServiceImpl(SpaceMapper spaceMapper, SpaceMemberMapper memberMapper, UserMapper userMapper,
                            DocMapper docMapper, DocVersionMapper versionMapper, DocCommentMapper commentMapper,
                            AttachmentMapper attachmentMapper, SpaceAccessService accessService,
                            AttachmentService attachmentService, DocExportService docExportService) {
        this.spaceMapper = spaceMapper;
        this.memberMapper = memberMapper;
        this.userMapper = userMapper;
        this.docMapper = docMapper;
        this.versionMapper = versionMapper;
        this.commentMapper = commentMapper;
        this.attachmentMapper = attachmentMapper;
        this.accessService = accessService;
        this.attachmentService = attachmentService;
        this.docExportService = docExportService;
    }

    @Override
    public List<SpaceVO> listMySpaces() {
        CurrentUser user = AuthContext.require();
        List<Space> spaces = loadVisibleSpaces(user);
        if (spaces.isEmpty()) {
            return List.of();
        }
        Map<Long, String> roles = resolveRoles(user, spaces);
        Map<Long, AppUser> owners = loadUsers(spaces.stream().map(Space::getOwnerId).toList());
        return spaces.stream()
                .map(space -> toVO(space, roles.get(space.getId()), owners.get(space.getOwnerId())))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SpaceVO createSpace(SpaceSaveDTO dto) {
        CurrentUser user = AuthContext.require();
        LocalDateTime now = LocalDateTime.now();
        Space space = new Space();
        space.setName(dto.getName().trim());
        space.setDescription(normalizeDescription(dto.getDescription()));
        space.setOwnerId(user.id());
        space.setCreatedAt(now);
        space.setUpdatedAt(now);
        spaceMapper.insert(space);
        insertOwnerMember(space.getId(), user.id(), now);
        docExportService.syncAll();
        return toVO(space, "OWNER", userMapper.selectById(user.id()));
    }

    @Override
    public SpaceVO getSpace(Long spaceId) {
        CurrentUser user = AuthContext.require();
        Space space = accessService.requireSpace(spaceId);
        String role = accessService.requireMember(spaceId, user);
        return toVO(space, role, userMapper.selectById(space.getOwnerId()));
    }

    @Override
    public SpaceVO updateSpace(Long spaceId, SpaceSaveDTO dto) {
        CurrentUser user = AuthContext.require();
        accessService.requireOwner(spaceId, user);
        Space space = accessService.requireSpace(spaceId);
        space.setName(dto.getName().trim());
        space.setDescription(normalizeDescription(dto.getDescription()));
        space.setUpdatedAt(LocalDateTime.now());
        spaceMapper.updateById(space);
        docExportService.syncAll();
        return toVO(space, "OWNER", userMapper.selectById(space.getOwnerId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSpace(Long spaceId) {
        CurrentUser user = AuthContext.require();
        accessService.requireOwner(spaceId, user);
        accessService.requireSpace(spaceId);
        List<Doc> docs = docMapper.selectList(Wrappers.<Doc>lambdaQuery().eq(Doc::getSpaceId, spaceId));
        List<Long> docIds = docs.stream().map(Doc::getId).toList();
        List<String> storedNames = attachmentMapper.selectList(Wrappers.<Attachment>lambdaQuery()
                        .eq(Attachment::getSpaceId, spaceId))
                .stream().map(Attachment::getStoredName).toList();
        deleteSpaceData(spaceId, docIds);
        storedNames.forEach(attachmentService::deleteStoredFileQuietly);
        docExportService.syncAll();
    }

    @Override
    public List<MemberVO> listMembers(Long spaceId) {
        CurrentUser user = AuthContext.require();
        accessService.requireMember(spaceId, user);
        return memberMapper.selectMemberVOs(spaceId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberVO addMember(Long spaceId, MemberAddDTO dto) {
        CurrentUser operator = AuthContext.require();
        accessService.requireOwner(spaceId, operator);
        AppUser target = requireEnabledUser(dto.getUsername().trim());
        assertNotMember(spaceId, target.getId());
        SpaceMember member = insertMember(spaceId, target, dto.getRole());
        return toMemberVO(member, target);
    }

    @Override
    public void updateMemberRole(Long spaceId, Long memberId, MemberRoleDTO dto) {
        CurrentUser operator = AuthContext.require();
        accessService.requireOwner(spaceId, operator);
        SpaceMember member = requireMemberRecord(spaceId, memberId);
        if ("OWNER".equals(member.getRole())) {
            throw BizException.badRequest("不能修改空间所有者的角色");
        }
        member.setRole(dto.getRole());
        memberMapper.updateById(member);
    }

    @Override
    public void removeMember(Long spaceId, Long memberId) {
        CurrentUser operator = AuthContext.require();
        accessService.requireOwner(spaceId, operator);
        SpaceMember member = requireMemberRecord(spaceId, memberId);
        if ("OWNER".equals(member.getRole())) {
            throw BizException.badRequest("不能移除空间所有者");
        }
        memberMapper.deleteById(memberId);
    }

    private List<Space> loadVisibleSpaces(CurrentUser user) {
        if (user.isAdmin()) {
            return spaceMapper.selectList(Wrappers.<Space>lambdaQuery().orderByDesc(Space::getUpdatedAt));
        }
        List<Long> spaceIds = memberMapper.selectList(Wrappers.<SpaceMember>lambdaQuery()
                        .eq(SpaceMember::getUserId, user.id()))
                .stream().map(SpaceMember::getSpaceId).toList();
        if (spaceIds.isEmpty()) {
            return List.of();
        }
        List<Space> spaces = new ArrayList<>(spaceMapper.selectBatchIds(spaceIds));
        spaces.sort((a, b) -> b.getUpdatedAt().compareTo(a.getUpdatedAt()));
        return spaces;
    }

    private Map<Long, String> resolveRoles(CurrentUser user, List<Space> spaces) {
        if (user.isAdmin()) {
            return spaces.stream().collect(Collectors.toMap(Space::getId, s -> "OWNER"));
        }
        return memberMapper.selectList(Wrappers.<SpaceMember>lambdaQuery().eq(SpaceMember::getUserId, user.id()))
                .stream().collect(Collectors.toMap(SpaceMember::getSpaceId, SpaceMember::getRole));
    }

    private Map<Long, AppUser> loadUsers(List<Long> userIds) {
        Set<Long> distinct = new HashSet<>(userIds);
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(distinct).stream().collect(Collectors.toMap(AppUser::getId, Function.identity()));
    }

    private SpaceVO toVO(Space space, String role, AppUser owner) {
        SpaceVO vo = new SpaceVO();
        vo.setId(space.getId());
        vo.setName(space.getName());
        vo.setDescription(space.getDescription());
        vo.setOwnerId(space.getOwnerId());
        vo.setOwnerName(owner == null ? "未知用户" : owner.getDisplayName());
        vo.setRole(role);
        vo.setMemberCount(memberMapper.selectCount(Wrappers.<SpaceMember>lambdaQuery().eq(SpaceMember::getSpaceId, space.getId())));
        vo.setDocCount(docMapper.selectCount(Wrappers.<Doc>lambdaQuery()
                .eq(Doc::getSpaceId, space.getId()).eq(Doc::getDeleted, 0).eq(Doc::getIsFolder, 0)));
        vo.setCreatedAt(space.getCreatedAt());
        vo.setUpdatedAt(space.getUpdatedAt());
        return vo;
    }

    private void insertOwnerMember(Long spaceId, Long userId, LocalDateTime now) {
        SpaceMember owner = new SpaceMember();
        owner.setSpaceId(spaceId);
        owner.setUserId(userId);
        owner.setRole("OWNER");
        owner.setCreatedAt(now);
        memberMapper.insert(owner);
    }

    private String normalizeDescription(String description) {
        return description == null ? "" : description.trim();
    }

    private void deleteSpaceData(Long spaceId, List<Long> docIds) {
        if (!docIds.isEmpty()) {
            versionMapper.delete(Wrappers.<DocVersion>lambdaQuery().in(DocVersion::getDocId, docIds));
            commentMapper.delete(Wrappers.<DocComment>lambdaQuery().in(DocComment::getDocId, docIds));
        }
        docMapper.delete(Wrappers.<Doc>lambdaQuery().eq(Doc::getSpaceId, spaceId));
        attachmentMapper.delete(Wrappers.<Attachment>lambdaQuery().eq(Attachment::getSpaceId, spaceId));
        memberMapper.delete(Wrappers.<SpaceMember>lambdaQuery().eq(SpaceMember::getSpaceId, spaceId));
        spaceMapper.deleteById(spaceId);
    }

    private AppUser requireEnabledUser(String username) {
        AppUser user = userMapper.selectOne(Wrappers.<AppUser>lambdaQuery().eq(AppUser::getUsername, username));
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw BizException.notFound("用户不存在或已停用：" + username);
        }
        return user;
    }

    private void assertNotMember(Long spaceId, Long userId) {
        Long count = memberMapper.selectCount(Wrappers.<SpaceMember>lambdaQuery()
                .eq(SpaceMember::getSpaceId, spaceId).eq(SpaceMember::getUserId, userId));
        if (count != null && count > 0) {
            throw BizException.conflict("该用户已是空间成员");
        }
    }

    private SpaceMember insertMember(Long spaceId, AppUser target, String role) {
        SpaceMember member = new SpaceMember();
        member.setSpaceId(spaceId);
        member.setUserId(target.getId());
        member.setRole(role);
        member.setCreatedAt(LocalDateTime.now());
        memberMapper.insert(member);
        return member;
    }

    private MemberVO toMemberVO(SpaceMember member, AppUser user) {
        MemberVO vo = new MemberVO();
        vo.setId(member.getId());
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setDisplayName(user.getDisplayName());
        vo.setRole(member.getRole());
        vo.setCreatedAt(member.getCreatedAt());
        return vo;
    }

    private SpaceMember requireMemberRecord(Long spaceId, Long memberId) {
        SpaceMember member = memberMapper.selectById(memberId);
        if (member == null || !spaceId.equals(member.getSpaceId())) {
            throw BizException.notFound("成员不存在");
        }
        return member;
    }
}