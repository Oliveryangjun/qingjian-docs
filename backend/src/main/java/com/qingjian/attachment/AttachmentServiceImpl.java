package com.qingjian.attachment;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.qingjian.attachment.entity.Attachment;
import com.qingjian.attachment.mapper.AttachmentMapper;
import com.qingjian.attachment.vo.AttachmentVO;
import com.qingjian.common.AuthContext;
import com.qingjian.common.BizException;
import com.qingjian.common.CurrentUser;
import com.qingjian.doc.entity.Doc;
import com.qingjian.doc.mapper.DocMapper;
import com.qingjian.space.SpaceAccessService;
import com.qingjian.user.entity.AppUser;
import com.qingjian.user.mapper.UserMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AttachmentServiceImpl implements AttachmentService {

    private static final Logger log = LoggerFactory.getLogger(AttachmentServiceImpl.class);

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp",
            "pdf", "txt", "md", "markdown", "csv", "json", "xml", "yaml", "yml", "log",
            "sql", "java",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx", "zip", "rar", "7z"
    );

    private static final Map<String, String> CONTENT_TYPES = Map.ofEntries(
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("gif", "image/gif"),
            Map.entry("webp", "image/webp"),
            Map.entry("pdf", "application/pdf"),
            Map.entry("txt", "text/plain;charset=UTF-8"),
            Map.entry("md", "text/plain;charset=UTF-8"),
            Map.entry("markdown", "text/plain;charset=UTF-8"),
            Map.entry("csv", "text/csv;charset=UTF-8"),
            Map.entry("json", "application/json;charset=UTF-8"),
            Map.entry("xml", "application/xml;charset=UTF-8"),
            Map.entry("yaml", "text/plain;charset=UTF-8"),
            Map.entry("yml", "text/plain;charset=UTF-8"),
            Map.entry("log", "text/plain;charset=UTF-8"),
            Map.entry("sql", "text/plain;charset=UTF-8"),
            Map.entry("java", "text/plain;charset=UTF-8"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("zip", "application/zip"),
            Map.entry("rar", "application/vnd.rar"),
            Map.entry("7z", "application/x-7z-compressed")
    );

    private final AttachmentMapper attachmentMapper;
    private final DocMapper docMapper;
    private final UserMapper userMapper;
    private final SpaceAccessService accessService;
    private final StorageProperties properties;
    private Path rootDir;

    public AttachmentServiceImpl(AttachmentMapper attachmentMapper, DocMapper docMapper, UserMapper userMapper,
                                 SpaceAccessService accessService, StorageProperties properties) {
        this.attachmentMapper = attachmentMapper;
        this.docMapper = docMapper;
        this.userMapper = userMapper;
        this.accessService = accessService;
        this.properties = properties;
    }

    @PostConstruct
    public void initStorage() {
        rootDir = Paths.get(properties.getUploadDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootDir);
            log.info("Attachment storage directory: {}", rootDir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建附件存储目录：" + rootDir, e);
        }
    }

    @Override
    public List<AttachmentVO> list(Long docId) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireMember(doc.getSpaceId(), user);
        List<Attachment> attachments = attachmentMapper.selectList(Wrappers.<Attachment>lambdaQuery()
                .eq(Attachment::getDocId, docId).eq(Attachment::getDeleted, 0)
                .orderByDesc(Attachment::getCreatedAt).orderByDesc(Attachment::getId));
        Map<Long, AppUser> users = loadUsers(attachments.stream().map(Attachment::getUploadedBy).toList());
        return attachments.stream().map(item -> toVO(item, users)).toList();
    }

    @Override
    public AttachmentVO upload(Long docId, MultipartFile file) {
        CurrentUser user = AuthContext.require();
        Doc doc = requireDoc(docId);
        accessService.requireEditor(doc.getSpaceId(), user);
        String originalName = normalizeOriginalName(file);
        String extension = resolveExtension(originalName);
        validateFile(file, extension);
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path target = resolveStoredPath(storedName);
        copyToDisk(file, target);
        try {
            Attachment attachment = insertAttachment(doc, originalName, storedName, extension, file.getSize(), user.id());
            return toVO(attachment, loadUsers(List.of(user.id())));
        } catch (RuntimeException e) {
            deleteStoredFileQuietly(storedName);
            throw e;
        }
    }

    @Override
    public void delete(Long attachmentId) {
        CurrentUser user = AuthContext.require();
        Attachment attachment = requireAttachment(attachmentId);
        accessService.requireEditor(attachment.getSpaceId(), user);
        attachment.setDeleted(1);
        attachmentMapper.updateById(attachment);
        deleteStoredFileQuietly(attachment.getStoredName());
    }

    @Override
    public ResponseEntity<Resource> content(Long attachmentId, boolean download) {
        CurrentUser user = AuthContext.require();
        Attachment attachment = requireAttachment(attachmentId);
        accessService.requireMember(attachment.getSpaceId(), user);
        Path path = resolveStoredPath(attachment.getStoredName());
        if (!Files.exists(path) || !Files.isReadable(path)) {
            throw BizException.notFound("附件文件不存在");
        }
        String extension = resolveExtension(attachment.getStoredName());
        boolean inline = !download && isInlineViewable(extension);
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(attachment.getOriginalName(), StandardCharsets.UTF_8).build();
        try {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .header(HttpHeaders.CONTENT_TYPE, attachment.getContentType())
                    .header("X-Content-Type-Options", "nosniff")
                    .contentLength(Files.size(path))
                    .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePrivate())
                    .body(new FileSystemResource(path));
        } catch (IOException e) {
            throw new IllegalStateException("读取附件失败", e);
        }
    }

    @Override
    public void deleteStoredFileQuietly(String storedName) {
        if (storedName == null || storedName.isBlank() || rootDir == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolveStoredPath(storedName));
        } catch (IOException e) {
            log.warn("Failed to delete attachment file: {}", storedName, e);
        }
    }

    private Doc requireDoc(Long docId) {
        Doc doc = docMapper.selectById(docId);
        if (doc == null || doc.getDeleted() != null && doc.getDeleted() == 1) {
            throw BizException.notFound("文档不存在或已被删除");
        }
        return doc;
    }

    private Attachment requireAttachment(Long attachmentId) {
        Attachment attachment = attachmentMapper.selectById(attachmentId);
        if (attachment == null || attachment.getDeleted() != null && attachment.getDeleted() == 1) {
            throw BizException.notFound("附件不存在或已被删除");
        }
        return attachment;
    }

    private String normalizeOriginalName(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("请选择要上传的文件");
        }
        String raw = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String name = Paths.get(raw.replace('\\', '/')).getFileName().toString().trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            name = "file";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    private String resolveExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private void validateFile(MultipartFile file, String extension) {
        if (extension.isEmpty() || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw BizException.badRequest("不支持的文件类型" + (extension.isEmpty() ? "" : "：" + extension));
        }
        if (file.getSize() > properties.getMaxFileSize()) {
            long mb = Math.max(1, properties.getMaxFileSize() / 1024 / 1024);
            throw BizException.badRequest("文件不能超过 " + mb + " MB");
        }
    }

    private void copyToDisk(MultipartFile file, Path target) {
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("保存附件失败", e);
        }
    }

    private Attachment insertAttachment(Doc doc, String originalName, String storedName, String extension,
                                        long size, Long userId) {
        Attachment attachment = new Attachment();
        attachment.setSpaceId(doc.getSpaceId());
        attachment.setDocId(doc.getId());
        attachment.setOriginalName(originalName);
        attachment.setStoredName(storedName);
        attachment.setContentType(CONTENT_TYPES.getOrDefault(extension, "application/octet-stream"));
        attachment.setFileSize(size);
        attachment.setUploadedBy(userId);
        attachment.setCreatedAt(LocalDateTime.now());
        attachment.setDeleted(0);
        attachmentMapper.insert(attachment);
        return attachment;
    }

    private Path resolveStoredPath(String storedName) {
        Path path = rootDir.resolve(storedName).normalize();
        if (!path.startsWith(rootDir)) {
            throw BizException.badRequest("非法的附件路径");
        }
        return path;
    }

    private boolean isInlineViewable(String extension) {
        return extension.equals("png") || extension.equals("jpg") || extension.equals("jpeg")
                || extension.equals("gif") || extension.equals("webp") || extension.equals("pdf")
                || extension.equals("txt") || extension.equals("md") || extension.equals("markdown");
    }

    private AttachmentVO toVO(Attachment item, Map<Long, AppUser> users) {
        AttachmentVO vo = new AttachmentVO();
        vo.setId(item.getId());
        vo.setDocId(item.getDocId());
        vo.setOriginalName(item.getOriginalName());
        vo.setContentType(item.getContentType());
        vo.setSize(item.getFileSize());
        vo.setUploadedBy(item.getUploadedBy());
        AppUser uploader = users.get(item.getUploadedBy());
        vo.setUploadedByName(uploader == null ? "未知用户" : uploader.getDisplayName());
        vo.setCreatedAt(item.getCreatedAt());
        vo.setUrl("/api/attachments/" + item.getId() + "/content");
        vo.setDownloadUrl("/api/attachments/" + item.getId() + "/download");
        vo.setImage(item.getContentType() != null && item.getContentType().startsWith("image/"));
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
}