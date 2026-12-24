package com.teamdocs.doc;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamdocs.attachment.StorageProperties;
import com.teamdocs.attachment.entity.Attachment;
import com.teamdocs.attachment.mapper.AttachmentMapper;
import com.teamdocs.doc.entity.Doc;
import com.teamdocs.doc.mapper.DocMapper;
import com.teamdocs.space.entity.Space;
import com.teamdocs.space.mapper.SpaceMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
public class DocExportService {

    private static final String MANIFEST_FILE = ".qingjian-manifest.json";
    private static final String README_FILE = "导出说明.txt";
    private static final String ATTACHMENTS_DIR = "attachments";
    private static final Pattern ATTACHMENT_LINK = Pattern.compile(
            "\\((?:https?://[^/)\\s]+)?/api/attachments/(\\d+)/(?:content|download)\\)");

    /** 单篇文档的导出包：无附件时是 .md，有附件时是 .zip（md + attachments 目录）。 */
    public record ExportPackage(String filename, String contentType, byte[] content) {
    }
    private static final String README_TEXT = """
            青简文档导出目录
            ================

            本目录由青简自动维护：每个空间对应一个文件夹，空间内的文件夹与文档按层级导出为 .md 文件。
            在青简中新增、编辑、移动、重命名或删除文档后，这里的文件会自动同步，方便直接浏览、搜索和自行导出。

            说明：
            1. 导出的 Markdown 文件第一行是文档标题，后面是正文；可以直接用常见 Markdown 编辑器打开。
            2. 为保护你手动放入的文件，青简只维护自己生成并记录在 .qingjian-manifest.json 中的文件，不会删除或覆盖你自行放入的其他文件。
            3. 这里是单向导出目录，直接修改这里的 .md 文件不会回写到线上文档；需要改内容请在青简页面中编辑。
            4. 请保留 .qingjian-manifest.json，删除后青简会把已有的同名文件当作你自行放置的文件，可能改用带文档编号的文件名。
            """;

    private final DocMapper docMapper;
    private final SpaceMapper spaceMapper;
    private final ObjectMapper objectMapper;
    private final AttachmentMapper attachmentMapper;
    private final Path root;
    private final Path attachmentRoot;

    public DocExportService(DocMapper docMapper, SpaceMapper spaceMapper, ObjectMapper objectMapper,
                            AttachmentMapper attachmentMapper, StorageProperties storageProperties,
                            @Value("${app.export.dir:../文档}") String exportDir) {
        this.docMapper = docMapper;
        this.spaceMapper = spaceMapper;
        this.objectMapper = objectMapper;
        this.attachmentMapper = attachmentMapper;
        this.root = Paths.get(exportDir).toAbsolutePath().normalize();
        this.attachmentRoot = Paths.get(storageProperties.getUploadDir()).toAbsolutePath().normalize();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void syncOnStartup() {
        syncAll();
    }

    /** 把线上空间与文档同步到磁盘导出目录，失败只记录日志不影响主流程。 */
    public synchronized void syncAll() {
        try {
            doSync();
        } catch (Exception e) {
            log.warn("同步文档导出目录失败: {}", root, e);
        }
    }

    private void doSync() throws IOException {
        Files.createDirectories(root);
        Path readme = root.resolve(README_FILE);
        if (!Files.exists(readme)) {
            Files.writeString(readme, README_TEXT, StandardCharsets.UTF_8);
        }
        Set<String> previous = readManifest();
        Set<String> current = new LinkedHashSet<>();
        List<Space> spaces = spaceMapper.selectList(Wrappers.<Space>lambdaQuery().orderByAsc(Space::getId));
        List<Doc> docs = docMapper.selectList(Wrappers.<Doc>lambdaQuery()
                .eq(Doc::getDeleted, 0).orderByAsc(Doc::getSortOrder).orderByAsc(Doc::getId));
        Map<Long, List<Doc>> docsBySpace = docs.stream().collect(Collectors.groupingBy(Doc::getSpaceId,
                LinkedHashMap::new, Collectors.toList()));
        Set<String> usedSpaceDirs = new HashSet<>();
        for (Space space : spaces) {
            String dirName = uniqueName(sanitize(space.getName(), "未命名空间"), usedSpaceDirs);
            Path spaceDir = root.resolve(dirName);
            Files.createDirectories(spaceDir);
            List<Doc> spaceDocs = docsBySpace.getOrDefault(space.getId(), List.of());
            if (spaceDocs.isEmpty()) {
                continue;
            }
            Set<Long> activeIds = spaceDocs.stream().map(Doc::getId).collect(Collectors.toSet());
            Map<Long, List<Doc>> childrenByParent = new LinkedHashMap<>();
            for (Doc doc : spaceDocs) {
                Long parentKey = doc.getParentId() != null && activeIds.contains(doc.getParentId())
                        ? doc.getParentId() : 0L;
                childrenByParent.computeIfAbsent(parentKey, key -> new ArrayList<>()).add(doc);
            }
            writeChildren(0L, spaceDir, childrenByParent, previous, current, new HashSet<>());
        }
        cleanupStale(previous, current);
        writeManifest(current);
    }

    private void writeChildren(Long parentKey, Path dir, Map<Long, List<Doc>> childrenByParent,
                               Set<String> previous, Set<String> current, Set<Long> visited) throws IOException {
        Set<String> usedNames = new HashSet<>();
        for (Doc node : childrenByParent.getOrDefault(parentKey, List.of())) {
            if (!visited.add(node.getId())) {
                continue;
            }
            if (isFolder(node)) {
                String folderName = uniqueName(sanitize(node.getTitle(), "未命名文件夹"), usedNames);
                Path folderDir = dir.resolve(folderName);
                if (Files.exists(folderDir) && !Files.isDirectory(folderDir)) {
                    folderDir = dir.resolve(uniqueName(folderName + " (" + node.getId() + ")", usedNames));
                }
                Files.createDirectories(folderDir);
                writeChildren(node.getId(), folderDir, childrenByParent, previous, current, visited);
                continue;
            }
            String base = sanitize(node.getTitle(), "未命名文档");
            String filename = uniqueMarkdownName(base, usedNames);
            Path target = dir.resolve(filename);
            String relative = root.relativize(target).toString().replace('\\', '/');
            if (Files.exists(target) && !previous.contains(relative)) {
                filename = uniqueMarkdownName(base + " (" + node.getId() + ")", usedNames);
                target = dir.resolve(filename);
                relative = root.relativize(target).toString().replace('\\', '/');
            }
            writeIfChanged(target, exportMarkdown(node, dir, previous, current));
            current.add(relative);
            if (!childrenByParent.getOrDefault(node.getId(), List.of()).isEmpty()) {
                String childDirName = uniqueName(base, usedNames);
                Path childDir = dir.resolve(childDirName);
                if (Files.exists(childDir) && !Files.isDirectory(childDir)) {
                    childDir = dir.resolve(uniqueName(base + " (" + node.getId() + ")", usedNames));
                }
                Files.createDirectories(childDir);
                writeChildren(node.getId(), childDir, childrenByParent, previous, current, visited);
            }
        }
    }

    private String exportMarkdown(Doc doc, Path dir, Set<String> previous, Set<String> current) {
        String title = doc.getTitle() == null || doc.getTitle().isBlank() ? "未命名文档" : doc.getTitle().trim();
        String body = doc.getContent() == null ? "" : doc.getContent().stripTrailing();
        if (!body.isEmpty()) {
            body = rewriteLocalAttachments(body, dir, previous, current);
        }
        return buildMarkdown(title, body);
    }

    private String buildMarkdown(String title, String body) {
        if (body == null || body.isEmpty()) {
            return "# " + title + "\n";
        }
        return "# " + title + "\n\n" + body + "\n";
    }

    /** 单篇文档导出：有引用附件时打包成 zip，并把正文里的附件链接改成包内相对路径。 */
    public ExportPackage buildExportPackage(Doc doc) {
        String title = doc.getTitle() == null || doc.getTitle().isBlank() ? "未命名文档" : doc.getTitle().trim();
        String safeTitle = sanitize(title, "未命名文档");
        String body = doc.getContent() == null ? "" : doc.getContent().stripTrailing();
        Map<Long, Attachment> attachments = loadAttachments(body);
        Map<Long, String> relativeById = new LinkedHashMap<>();
        Map<Long, Path> sourceById = new LinkedHashMap<>();
        for (Attachment attachment : attachments.values()) {
            Path source = resolveStoredAttachment(attachment);
            if (source == null) {
                continue;
            }
            relativeById.put(attachment.getId(), ATTACHMENTS_DIR + "/" + attachmentFileName(attachment));
            sourceById.put(attachment.getId(), source);
        }
        String markdown = buildMarkdown(title, rewriteAttachmentLinks(body, relativeById));
        byte[] markdownBytes = markdown.getBytes(StandardCharsets.UTF_8);
        if (relativeById.isEmpty()) {
            return new ExportPackage(safeTitle + ".md", "text/markdown;charset=UTF-8", markdownBytes);
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            zip.putNextEntry(new ZipEntry(safeTitle + ".md"));
            zip.write(markdownBytes);
            zip.closeEntry();
            for (Map.Entry<Long, String> entry : relativeById.entrySet()) {
                Path source = sourceById.get(entry.getKey());
                if (source == null) {
                    continue;
                }
                zip.putNextEntry(new ZipEntry(entry.getValue()));
                zip.write(Files.readAllBytes(source));
                zip.closeEntry();
            }
            zip.finish();
            return new ExportPackage(safeTitle + ".zip", "application/zip", out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("导出文档失败", e);
        }
    }

    /** 自动导出目录：把文档引用的附件复制到同级 attachments 目录，正文链接改为相对路径。 */
    private String rewriteLocalAttachments(String body, Path dir, Set<String> previous, Set<String> current) {
        Map<Long, Attachment> attachments = loadAttachments(body);
        if (attachments.isEmpty()) {
            return body;
        }
        Map<Long, String> relativeById = new HashMap<>();
        for (Attachment attachment : attachments.values()) {
            Path source = resolveStoredAttachment(attachment);
            if (source == null) {
                continue;
            }
            String linkPath = copyAttachmentToExportDir(attachment, source, dir, previous, current);
            if (linkPath != null) {
                relativeById.put(attachment.getId(), linkPath);
            }
        }
        return rewriteAttachmentLinks(body, relativeById);
    }

    private String copyAttachmentToExportDir(Attachment attachment, Path source, Path dir,
                                             Set<String> previous, Set<String> current) {
        Path attachDir = dir.resolve(ATTACHMENTS_DIR);
        String fileName = attachmentFileName(attachment);
        Path target = attachDir.resolve(fileName);
        String relative = relativePath(target);
        if (Files.exists(target) && !previous.contains(relative)) {
            target = attachDir.resolve(uniqueAttachmentName(fileName, attachDir, previous));
            relative = relativePath(target);
        }
        try {
            writeBytesIfChanged(target, Files.readAllBytes(source));
        } catch (IOException e) {
            log.warn("导出附件失败: {}", source, e);
            return null;
        }
        current.add(relative);
        return ATTACHMENTS_DIR + "/" + target.getFileName();
    }

    private String uniqueAttachmentName(String fileName, Path attachDir, Set<String> previous) {
        int dot = fileName.lastIndexOf('.');
        String stem = dot > 0 ? fileName.substring(0, dot) : fileName;
        String extension = dot > 0 ? fileName.substring(dot) : "";
        int seq = 2;
        String candidate = fileName;
        while (Files.exists(attachDir.resolve(candidate)) && !previous.contains(relativePath(attachDir.resolve(candidate)))) {
            candidate = stem + "_" + seq++ + extension;
        }
        return candidate;
    }

    private Map<Long, Attachment> loadAttachments(String body) {
        if (body == null || body.isEmpty()) {
            return Map.of();
        }
        Set<Long> ids = new LinkedHashSet<>();
        Matcher matcher = ATTACHMENT_LINK.matcher(body);
        while (matcher.find()) {
            try {
                ids.add(Long.parseLong(matcher.group(1)));
            } catch (NumberFormatException ignored) {
                // 非数字附件编号，保持原文
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Attachment> result = new LinkedHashMap<>();
        for (Attachment attachment : attachmentMapper.selectBatchIds(ids)) {
            if (attachment != null && (attachment.getDeleted() == null || attachment.getDeleted() == 0)) {
                result.put(attachment.getId(), attachment);
            }
        }
        return result;
    }

    private String rewriteAttachmentLinks(String body, Map<Long, String> relativeById) {
        if (body == null || body.isEmpty() || relativeById == null || relativeById.isEmpty()) {
            return body;
        }
        Matcher matcher = ATTACHMENT_LINK.matcher(body);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            Long id = null;
            try {
                id = Long.parseLong(matcher.group(1));
            } catch (NumberFormatException ignored) {
                // 非数字附件编号，保持原文
            }
            String relative = id == null ? null : relativeById.get(id);
            String replacement = relative == null ? matcher.group() : "(" + relative + ")";
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private Path resolveStoredAttachment(Attachment attachment) {
        if (attachment == null || attachment.getStoredName() == null || attachment.getStoredName().isBlank()) {
            return null;
        }
        if (attachment.getDeleted() != null && attachment.getDeleted() != 0) {
            return null;
        }
        Path path = attachmentRoot.resolve(attachment.getStoredName()).normalize();
        if (!path.startsWith(attachmentRoot) || !Files.isRegularFile(path)) {
            return null;
        }
        return path;
    }

    private String attachmentFileName(Attachment attachment) {
        String name = sanitize(attachment.getOriginalName(), "附件").replaceAll("[\\s()]", "_");
        String prefix = attachment.getId() == null ? "" : attachment.getId() + "_";
        return prefix + name;
    }

    private void writeBytesIfChanged(Path target, byte[] content) throws IOException {
        if (Files.isRegularFile(target)) {
            try {
                if (Arrays.equals(content, Files.readAllBytes(target))) {
                    return;
                }
            } catch (IOException ignored) {
                // 读取失败时直接覆盖写入
            }
        }
        Files.createDirectories(target.getParent());
        Files.write(target, content);
    }

    private void writeIfChanged(Path target, String content) throws IOException {
        if (Files.isRegularFile(target)) {
            try {
                if (content.equals(Files.readString(target, StandardCharsets.UTF_8))) {
                    return;
                }
            } catch (IOException ignored) {
                // 读取失败时直接覆盖写入
            }
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    private void cleanupStale(Set<String> previous, Set<String> current) {
        for (String relative : previous) {
            if (current.contains(relative)) {
                continue;
            }
            Path target = root.resolve(relative).normalize();
            if (!target.startsWith(root) || target.equals(root)) {
                continue;
            }
            try {
                if (Files.deleteIfExists(target)) {
                    pruneEmptyParents(target.getParent());
                }
            } catch (IOException e) {
                log.debug("清理过期导出文件失败: {}", target, e);
            }
        }
    }

    private void pruneEmptyParents(Path dir) {
        Path cursor = dir;
        while (cursor != null && cursor.startsWith(root) && !cursor.equals(root)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(cursor)) {
                if (stream.iterator().hasNext()) {
                    return;
                }
            } catch (IOException e) {
                return;
            }
            try {
                Files.delete(cursor);
            } catch (IOException e) {
                return;
            }
            cursor = cursor.getParent();
        }
    }

    private Set<String> readManifest() {
        Path manifest = root.resolve(MANIFEST_FILE);
        Set<String> result = new LinkedHashSet<>();
        if (!Files.isRegularFile(manifest)) {
            return result;
        }
        try {
            JsonNode node = objectMapper.readTree(manifest.toFile());
            JsonNode files = node == null ? null : node.get("files");
            if (files != null && files.isArray()) {
                for (JsonNode item : files) {
                    if (item != null && item.isTextual() && !item.asText().isBlank()) {
                        result.add(item.asText());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("读取导出清单失败，将按无清单处理: {}", manifest, e);
        }
        return result;
    }

    private void writeManifest(Set<String> current) throws IOException {
        Map<String, Object> manifest = new HashMap<>();
        manifest.put("files", new ArrayList<>(current));
        Files.writeString(root.resolve(MANIFEST_FILE),
                objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(manifest),
                StandardCharsets.UTF_8);
    }

    private String relativePath(Path path) {
        return root.relativize(path).toString().replace('\\', '/');
    }

    private String uniqueMarkdownName(String base, Set<String> used) {
        String stem = base.endsWith(".md") ? base.substring(0, base.length() - 3) : base;
        String candidate = stem + ".md";
        int seq = 2;
        while (!used.add(candidate.toLowerCase(Locale.ROOT))) {
            candidate = stem + " (" + seq++ + ").md";
        }
        return candidate;
    }

    private String uniqueName(String base, Set<String> used) {
        String candidate = base;
        int seq = 2;
        while (!used.add(candidate.toLowerCase(Locale.ROOT))) {
            candidate = base + " (" + seq++ + ")";
        }
        return candidate;
    }

    private String sanitize(String rawTitle, String fallback) {
        String title = rawTitle == null ? "" : rawTitle.trim();
        if (title.isEmpty()) {
            title = fallback;
        }
        String cleaned = title.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_")
                .replaceAll("\\s+", " ")
                .trim();
        while (cleaned.endsWith(".") || cleaned.endsWith(" ")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        if (cleaned.isEmpty()) {
            cleaned = fallback;
        }
        if (cleaned.length() > 80) {
            cleaned = cleaned.substring(0, 80).trim();
        }
        if (cleaned.matches("(?i)^(con|prn|aux|nul|com[1-9]|lpt[1-9])$")) {
            cleaned = "_" + cleaned;
        }
        return cleaned;
    }

    private boolean isFolder(Doc doc) {
        return doc != null && doc.getIsFolder() != null && doc.getIsFolder() == 1;
    }
}