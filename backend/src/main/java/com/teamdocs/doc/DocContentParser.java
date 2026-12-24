package com.teamdocs.doc;

import com.teamdocs.common.BizException;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class DocContentParser {

    private static final int MAX_TITLE_LENGTH = 120;
    private static final int EXCEL_MAX_ROWS = 3000;
    private static final int EXCEL_MAX_COLS = 60;
    private static final Pattern MARKDOWN_H1 = Pattern.compile("^#\\s+(.+)$");
    private static final Pattern HEADING_STYLE = Pattern.compile("(?:heading|标题)([1-6])");

    public record ParsedDocument(String title, String content) {
    }

    /** 按扩展名解析导入文件，统一转换为 Markdown 正文。 */
    public ParsedDocument parse(String originalFilename, MultipartFile file) {
        String filename = baseFilename(originalFilename);
        String ext = extensionOf(filename);
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw BizException.badRequest("读取上传文件失败");
        }
        if (bytes.length == 0) {
            throw BizException.badRequest("文件内容为空");
        }
        try {
            return switch (ext) {
                case "md", "markdown" -> parseMarkdown(filename, bytes);
                case "docx" -> parseDocx(filename, bytes);
                case "doc" -> parseDoc(filename, bytes);
                case "xlsx", "xls" -> parseExcel(filename, bytes);
                default -> throw BizException.badRequest("仅支持导入 .md / .docx / .doc / .xlsx / .xls 文件");
            };
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("解析导入文件失败: {}", filename, e);
            throw BizException.badRequest("文件解析失败，请确认文件未损坏且格式正确");
        }
    }

    private ParsedDocument parseMarkdown(String filename, byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        if (text.isBlank()) {
            throw BizException.badRequest("Markdown 文件内容为空");
        }
        String title = clampTitle(baseName(filename));
        String content = text.stripLeading();
        String[] lines = content.split("\n", 2);
        Matcher matcher = MARKDOWN_H1.matcher(lines[0]);
        if (matcher.matches()) {
            String heading = cleanTitle(matcher.group(1));
            if (!heading.isBlank()) {
                title = clampTitle(heading);
                content = lines.length > 1 ? lines[1].stripLeading() : "";
            }
        }
        return new ParsedDocument(title, content.stripTrailing());
    }

    private ParsedDocument parseDocx(String filename, byte[] bytes) throws Exception {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            String title = clampTitle(baseName(filename));
            StringBuilder content = new StringBuilder();
            boolean seenBlock = false;
            for (IBodyElement element : document.getBodyElements()) {
                if (element instanceof XWPFParagraph paragraph) {
                    String markdown = paragraphToMarkdown(paragraph);
                    if (markdown.isBlank()) {
                        continue;
                    }
                    if (!seenBlock && isTitleStyle(paragraph)) {
                        String plain = cleanTitle(paragraph.getText() == null ? "" : paragraph.getText());
                        if (!plain.isBlank()) {
                            title = clampTitle(plain);
                            seenBlock = true;
                            continue;
                        }
                    }
                    appendBlock(content, markdown);
                    seenBlock = true;
                } else if (element instanceof XWPFTable table) {
                    String markdown = tableToMarkdown(table);
                    if (!markdown.isBlank()) {
                        appendBlock(content, markdown);
                        seenBlock = true;
                    }
                }
            }
            String text = content.toString().trim();
            if (text.isEmpty()) {
                throw BizException.badRequest("Word 文档没有可导入的文字内容");
            }
            return new ParsedDocument(title, text);
        }
    }

    private ParsedDocument parseDoc(String filename, byte[] bytes) throws Exception {
        try (HWPFDocument document = new HWPFDocument(new ByteArrayInputStream(bytes))) {
            WordExtractor extractor = new WordExtractor(document);
            StringBuilder content = new StringBuilder();
            for (String raw : extractor.getParagraphText()) {
                if (raw == null) {
                    continue;
                }
                String paragraph = raw.replace("\u0007", " ")
                        .replace("\u000c", "")
                        .replace("\r", "")
                        .replace("\n", " ")
                        .replaceAll("[\\p{Cntrl}&&[^\t]]", "")
                        .trim();
                if (!paragraph.isEmpty()) {
                    appendBlock(content, paragraph);
                }
            }
            String text = content.toString().trim();
            if (text.isEmpty()) {
                throw BizException.badRequest("Word 文档没有可导入的文字内容");
            }
            return new ParsedDocument(clampTitle(baseName(filename)), text);
        }
    }

    private ParsedDocument parseExcel(String filename, byte[] bytes) throws Exception {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            DataFormatter formatter = new DataFormatter(Locale.CHINA);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            StringBuilder content = new StringBuilder();
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                boolean[] truncated = {false};
                List<List<String>> rows = readSheet(sheet, formatter, evaluator, truncated);
                if (rows.isEmpty()) {
                    continue;
                }
                String sheetName = cleanTitle(sheet.getSheetName() == null ? "" : sheet.getSheetName());
                if (sheetName.isBlank()) {
                    sheetName = "工作表" + (i + 1);
                }
                StringBuilder block = new StringBuilder("## ").append(sheetName).append("\n\n")
                        .append(markdownTable(rows));
                if (truncated[0]) {
                    block.append("\n\n> 表格较大，仅导入前 ").append(EXCEL_MAX_ROWS).append(" 行、")
                            .append(EXCEL_MAX_COLS).append(" 列。");
                }
                appendBlock(content, block.toString());
            }
            String text = content.toString().trim();
            if (text.isEmpty()) {
                throw BizException.badRequest("Excel 文件没有可导入的内容");
            }
            return new ParsedDocument(clampTitle(baseName(filename)), text);
        }
    }

    private List<List<String>> readSheet(Sheet sheet, DataFormatter formatter, FormulaEvaluator evaluator,
                                         boolean[] truncated) {
        List<List<String>> rows = new ArrayList<>();
        if (sheet == null) {
            return rows;
        }
        int maxCols = 0;
        int firstRow = Math.max(0, sheet.getFirstRowNum());
        int lastRow = sheet.getLastRowNum();
        for (int r = firstRow; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            int lastCell = row.getLastCellNum();
            if (lastCell > EXCEL_MAX_COLS) {
                truncated[0] = true;
            }
            int cellCount = Math.min(Math.max(lastCell, 0), EXCEL_MAX_COLS);
            List<String> values = new ArrayList<>();
            boolean nonEmpty = false;
            for (int c = 0; c < cellCount; c++) {
                String value = readCell(row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL),
                        formatter, evaluator);
                values.add(value);
                if (!value.isBlank()) {
                    nonEmpty = true;
                }
            }
            if (!nonEmpty) {
                continue;
            }
            if (rows.size() >= EXCEL_MAX_ROWS) {
                truncated[0] = true;
                break;
            }
            rows.add(values);
            maxCols = Math.max(maxCols, values.size());
        }
        for (List<String> values : rows) {
            while (values.size() < maxCols) {
                values.add("");
            }
        }
        return rows;
    }

    private String readCell(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return "";
        }
        try {
            return formatter.formatCellValue(cell, evaluator).trim();
        } catch (Exception e) {
            try {
                return formatter.formatCellValue(cell).trim();
            } catch (Exception ignored) {
                return "";
            }
        }
    }

    private String paragraphToMarkdown(XWPFParagraph paragraph) {
        String text = buildRuns(paragraph).trim();
        if (text.isEmpty()) {
            return "";
        }
        int headingLevel = headingLevel(paragraph);
        if (headingLevel > 0) {
            return "#".repeat(headingLevel) + " " + text;
        }
        String style = styleText(paragraph);
        if (style.contains("quote") || style.contains("引用")) {
            return "> " + text;
        }
        if (style.contains("listbullet") || style.contains("listnumber")) {
            return "- " + text;
        }
        if (paragraph.getNumID() != null) {
            int level = 0;
            BigInteger ilvl = paragraph.getNumIlvl();
            if (ilvl != null) {
                level = Math.min(3, Math.max(0, ilvl.intValue()));
            }
            return "  ".repeat(level) + "- " + text;
        }
        return text;
    }

    private String buildRuns(XWPFParagraph paragraph) {
        StringBuilder builder = new StringBuilder();
        for (XWPFRun run : paragraph.getRuns()) {
            String text = run.text();
            if (text == null || text.isEmpty()) {
                continue;
            }
            text = text.replace("\t", " ").replace("\r", " ").replace("\n", " ");
            if (text.trim().isEmpty()) {
                builder.append(text);
                continue;
            }
            int lead = 0;
            while (lead < text.length() && Character.isWhitespace(text.charAt(lead))) {
                lead++;
            }
            int tail = text.length();
            while (tail > lead && Character.isWhitespace(text.charAt(tail - 1))) {
                tail--;
            }
            String prefix = "";
            String suffix = "";
            if (run.isBold() && run.isItalic()) {
                prefix = "***";
                suffix = "***";
            } else if (run.isBold()) {
                prefix = "**";
                suffix = "**";
            } else if (run.isItalic()) {
                prefix = "*";
                suffix = "*";
            }
            if (run.isStrikeThrough()) {
                prefix = "~~" + prefix;
                suffix = suffix + "~~";
            }
            builder.append(text, 0, lead)
                    .append(prefix).append(text, lead, tail).append(suffix)
                    .append(text, tail, text.length());
        }
        if (builder.length() == 0) {
            return paragraph.getText() == null ? "" : paragraph.getText();
        }
        return builder.toString();
    }

    private int headingLevel(XWPFParagraph paragraph) {
        String style = styleText(paragraph);
        Matcher matcher = HEADING_STYLE.matcher(style);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        return 0;
    }

    private boolean isTitleStyle(XWPFParagraph paragraph) {
        String name = paragraph.getStyle() == null ? "" : paragraph.getStyle().trim().toLowerCase(Locale.ROOT);
        String id = paragraph.getStyleID() == null ? "" : paragraph.getStyleID().trim().toLowerCase(Locale.ROOT);
        return "title".equals(name) || "title".equals(id)
                || "标题".equals(name) || "标题".equals(id)
                || headingLevel(paragraph) == 1;
    }

    private String styleText(XWPFParagraph paragraph) {
        String name = paragraph.getStyle() == null ? "" : paragraph.getStyle();
        String id = paragraph.getStyleID() == null ? "" : paragraph.getStyleID();
        return (name + " " + id).toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private String tableToMarkdown(XWPFTable table) {
        List<List<String>> rows = new ArrayList<>();
        for (XWPFTableRow row : table.getRows()) {
            List<String> values = new ArrayList<>();
            boolean nonEmpty = false;
            for (XWPFTableCell cell : row.getTableCells()) {
                String text = cell.getText() == null ? "" : cell.getText().trim();
                values.add(text);
                if (!text.isBlank()) {
                    nonEmpty = true;
                }
            }
            if (nonEmpty) {
                rows.add(values);
            }
        }
        return markdownTable(rows);
    }

    private String markdownTable(List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) {
            return "";
        }
        int cols = 0;
        for (List<String> row : rows) {
            cols = Math.max(cols, row.size());
        }
        if (cols == 0) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        appendTableRow(builder, rows.get(0), cols, true);
        builder.append('|');
        for (int c = 0; c < cols; c++) {
            builder.append(" --- |");
        }
        builder.append('\n');
        for (int r = 1; r < rows.size(); r++) {
            appendTableRow(builder, rows.get(r), cols, false);
        }
        return builder.toString().stripTrailing();
    }

    private void appendTableRow(StringBuilder builder, List<String> row, int cols, boolean header) {
        builder.append('|');
        for (int c = 0; c < cols; c++) {
            String value = c < row.size() ? row.get(c) : "";
            value = value == null ? "" : value.trim();
            if (header && value.isBlank()) {
                value = "列" + (c + 1);
            }
            value = value.replace("\r\n", "\n").replace('\r', '\n')
                    .replace("|", "\\|").replace("\n", "<br>");
            builder.append(' ').append(value).append(" |");
        }
        builder.append('\n');
    }

    private void appendBlock(StringBuilder builder, String block) {
        if (builder.length() > 0) {
            builder.append("\n\n");
        }
        builder.append(block);
    }

    private String baseFilename(String originalFilename) {
        String raw = originalFilename == null ? "" : originalFilename;
        raw = raw.replace('\\', '/');
        int slash = raw.lastIndexOf('/');
        return slash >= 0 ? raw.substring(slash + 1) : raw;
    }

    private String baseName(String filename) {
        String name = Paths.get(filename).getFileName().toString().trim();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return base.isBlank() ? "导入文档" : base;
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String cleanTitle(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("[\\p{Cntrl}&&[^\t]]", " ")
                .replaceAll("[*_`~]+", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String clampTitle(String raw) {
        String title = cleanTitle(raw);
        if (title.isEmpty()) {
            title = "导入文档";
        }
        return title.length() > MAX_TITLE_LENGTH ? title.substring(0, MAX_TITLE_LENGTH).trim() : title;
    }
}