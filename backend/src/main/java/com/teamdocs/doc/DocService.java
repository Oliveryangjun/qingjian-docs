package com.teamdocs.doc;

import com.teamdocs.doc.dto.DocCreateDTO;
import com.teamdocs.doc.dto.DocMoveDTO;
import com.teamdocs.doc.dto.DocUpdateDTO;
import com.teamdocs.doc.vo.DocDetailVO;
import com.teamdocs.doc.vo.DocExportFileVO;
import com.teamdocs.doc.vo.DocTreeVO;
import com.teamdocs.doc.vo.DocVersionDetailVO;
import com.teamdocs.doc.vo.DocVersionVO;
import com.teamdocs.doc.vo.SearchResultVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface DocService {

    /** 查询空间文档树。 */
    List<DocTreeVO> tree(Long spaceId);

    /** 新建文档，默认创建第 1 版。 */
    DocDetailVO create(Long spaceId, DocCreateDTO dto);

    /** 导入 Markdown / Word / Excel 文件并创建为文档。 */
    DocDetailVO importDocument(Long spaceId, Long parentId, MultipartFile file);

    /** 导出单篇文档：无附件返回 .md，有附件返回 .zip（md + attachments）。 */
    DocExportFileVO export(Long docId);

    /** 查询文档详情。 */
    DocDetailVO detail(Long docId);

    /** 保存标题与正文，版本号不匹配时返回 409。 */
    DocDetailVO update(Long docId, DocUpdateDTO dto);

    /** 移动或调整文档顺序。 */
    List<DocTreeVO> move(Long docId, DocMoveDTO dto);

    /** 删除文档及其子树，附件和评论同步逻辑删除。 */
    void delete(Long docId);

    /** 查询版本列表，不含正文。 */
    List<DocVersionVO> versions(Long docId);

    /** 查询某个版本的完整内容。 */
    DocVersionDetailVO versionDetail(Long docId, Integer versionNo);

    /** 回滚到指定版本，并生成一条新的回滚版本记录。 */
    DocDetailVO rollback(Long docId, Integer versionNo);

    /** 批量删除历史版本（当前版本不可删除），返回实际删除数量。 */
    int deleteVersions(Long docId, List<Integer> versionNos);

    /** 在可访问范围内按标题或正文搜索。 */
    List<SearchResultVO> search(String searchText, Long spaceId);
}