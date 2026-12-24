package com.qingjian.doc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingjian.doc.entity.Doc;
import com.qingjian.doc.vo.DocSearchRow;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

public interface DocMapper extends BaseMapper<Doc> {

    /** 基于版本号做乐观锁更新正文，返回受影响行数。 */
    @Update("""
            UPDATE doc
            SET title = #{title}, content = #{content}, version = #{newVersion},
                updated_by = #{userId}, updated_at = #{now}
            WHERE id = #{id} AND version = #{expectedVersion} AND deleted = 0
            """)
    int updateContentWithVersion(@Param("id") Long id, @Param("title") String title,
                                 @Param("content") String content, @Param("newVersion") int newVersion,
                                 @Param("expectedVersion") int expectedVersion, @Param("userId") Long userId,
                                 @Param("now") LocalDateTime now);

    /** 更新节点父级与排序号。 */
    @Update("""
            UPDATE doc
            SET parent_id = #{parentId}, sort_order = #{sortOrder}, updated_at = #{now}
            WHERE id = #{id} AND deleted = 0
            """)
    int updatePosition(@Param("id") Long id, @Param("parentId") Long parentId,
                       @Param("sortOrder") int sortOrder, @Param("now") LocalDateTime now);

    /** 批量逻辑删除文档。 */
    @Update("""
            <script>
            UPDATE doc
            SET deleted = 1, updated_by = #{userId}, updated_at = #{now}
            WHERE deleted = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    int softDeleteByIds(@Param("ids") List<Long> ids, @Param("userId") Long userId, @Param("now") LocalDateTime now);

    /** 按标题或正文模糊搜索当前用户可访问的文档，标题命中优先。 */
    @Select("""
            <script>
            SELECT d.id, d.space_id, d.title, d.content, d.updated_at,
                   s.name AS space_name, u.display_name AS updated_by_name
            FROM doc d
            JOIN doc_space s ON s.id = d.space_id
            JOIN app_user u ON u.id = d.updated_by
            WHERE d.deleted = 0
              AND d.is_folder = 0
              AND (d.title LIKE CONCAT('%', CAST(#{q} AS TEXT), '%') OR d.content LIKE CONCAT('%', CAST(#{q} AS TEXT), '%'))
              <if test="spaceId != null">AND d.space_id = #{spaceId}</if>
              <if test="!admin">
                AND EXISTS (
                    SELECT 1 FROM space_member m
                    WHERE m.space_id = d.space_id AND m.user_id = #{userId}
                )
              </if>
            ORDER BY (CASE WHEN d.title LIKE CONCAT('%', CAST(#{q} AS TEXT), '%') THEN 0 ELSE 1 END), d.updated_at DESC
            LIMIT 60
            </script>
            """)
    List<DocSearchRow> searchDocs(@Param("q") String q, @Param("spaceId") Long spaceId,
                                  @Param("userId") Long userId, @Param("admin") boolean admin);
}