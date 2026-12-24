package com.teamdocs.doc;

import com.teamdocs.common.BizException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocContentParserTest {

    private static XWPFStyle paragraphStyle(String id, String name) {
        CTStyle ctStyle = CTStyle.Factory.newInstance();
        ctStyle.setType(STStyleType.PARAGRAPH);
        ctStyle.setStyleId(id);
        ctStyle.addNewName().setVal(name);
        return new XWPFStyle(ctStyle);
    }

    private final DocContentParser parser = new DocContentParser();

    @Test
    void parsesMarkdownAndUsesFirstHeadingAsTitle() {
        byte[] bytes = "# 使用手册\n\n## 安装\n\n运行 docker compose up。".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "guide.md", "text/markdown", bytes);

        DocContentParser.ParsedDocument parsed = parser.parse("guide.md", file);

        assertEquals("使用手册", parsed.title());
        assertEquals("## 安装\n\n运行 docker compose up。", parsed.content());
    }

    @Test
    void parsesDocxTitleHeadingBoldTextAndTable() throws Exception {
        byte[] bytes;
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFStyles styles = document.createStyles();
            styles.addStyle(paragraphStyle("Title", "Title"));
            styles.addStyle(paragraphStyle("Heading1", "heading 1"));

            XWPFParagraph title = document.createParagraph();
            title.setStyle("Title");
            title.createRun().setText("项目说明");

            XWPFParagraph heading = document.createParagraph();
            heading.setStyle("Heading1");
            heading.createRun().setText("背景");

            XWPFParagraph body = document.createParagraph();
            body.createRun().setBold(true);
            body.getRuns().get(0).setText("重点内容");

            XWPFTable table = document.createTable(2, 2);
            table.getRow(0).getCell(0).setText("字段");
            table.getRow(0).getCell(1).setText("说明");
            table.getRow(1).getCell(0).setText("名称");
            table.getRow(1).getCell(1).setText("文档标题");

            document.write(out);
            bytes = out.toByteArray();
        }
        MockMultipartFile file = new MockMultipartFile("file", "demo.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", bytes);

        DocContentParser.ParsedDocument parsed = parser.parse("demo.docx", file);

        assertEquals("项目说明", parsed.title());
        assertTrue(parsed.content().contains("# 背景"));
        assertTrue(parsed.content().contains("**重点内容**"));
        assertTrue(parsed.content().contains("| 字段 | 说明 |"));
        assertTrue(parsed.content().contains("| 名称 | 文档标题 |"));
    }

    @Test
    void parsesExcelSheetAsMarkdownTableAndFallsBackToFilenameTitle() throws Exception {
        byte[] bytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("清单");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("名称");
            header.createCell(1).setCellValue("数量");
            Row data = sheet.createRow(1);
            data.createCell(0).setCellValue("服务器");
            data.createCell(1).setCellValue(2);
            workbook.write(out);
            bytes = out.toByteArray();
        }
        MockMultipartFile file = new MockMultipartFile("file", "清单.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);

        DocContentParser.ParsedDocument parsed = parser.parse("清单.xlsx", file);

        assertEquals("清单", parsed.title());
        assertTrue(parsed.content().contains("## 清单"));
        assertTrue(parsed.content().contains("| 名称 | 数量 |"));
        assertTrue(parsed.content().contains("| 服务器 | 2 |"));
    }

    @Test
    void rejectsUnsupportedExtensionAndEmptyContent() {
        MockMultipartFile txt = new MockMultipartFile("file", "note.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8));
        BizException extError = assertThrows(BizException.class, () -> parser.parse("note.txt", txt));
        assertEquals(400, extError.getStatus());

        MockMultipartFile empty = new MockMultipartFile("file", "empty.md", "text/markdown", new byte[0]);
        BizException emptyError = assertThrows(BizException.class, () -> parser.parse("empty.md", empty));
        assertEquals(400, emptyError.getStatus());
    }
}