package com.teamdocs.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamdocs.space.entity.SpaceMember;
import com.teamdocs.space.vo.MemberVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface SpaceMemberMapper extends BaseMapper<SpaceMember> {

    /** 查询空间成员及用户展示信息，所有者排在最前。 */
    @Select("""
            SELECT m.id, m.user_id, u.username, u.display_name, m.role, m.created_at
            FROM space_member m
            JOIN app_user u ON u.id = m.user_id
            WHERE m.space_id = #{spaceId}
            ORDER BY CASE m.role
                         WHEN 'OWNER' THEN 0
                         WHEN 'EDITOR' THEN 1
                         WHEN 'VIEWER' THEN 2
                         ELSE 3
                     END, m.id
            """)
    List<MemberVO> selectMemberVOs(@Param("spaceId") Long spaceId);
}